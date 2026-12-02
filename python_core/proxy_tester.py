"""
Multi-threaded asynchronous proxy tester core engine.

Supports HTTP, SOCKS4, and SOCKS5 proxies using aiohttp (+ aiohttp_socks for SOCKS),
aiofiles for asynchronous proxy list loading and CSV/JSON result exporting,
and ThreadPoolExecutor to distribute async event loops across worker threads.
"""

from __future__ import annotations

import argparse
import asyncio
import csv
import io
import json
import statistics
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import asdict, dataclass, field
from enum import Enum
from pathlib import Path
from typing import Callable, Iterable, List, Optional
from urllib.parse import urlparse

import aiofiles
import aiohttp
from aiohttp_socks import ProxyConnector


class ProxyProtocol(str, Enum):
    HTTP = "HTTP"
    SOCKS4 = "SOCKS4"
    SOCKS5 = "SOCKS5"

    @classmethod
    def parse(cls, value: str) -> "ProxyProtocol":
        normalized = value.strip().upper()
        if normalized in ("HTTP", "HTTPS"):
            return cls.HTTP
        if normalized == "SOCKS4":
            return cls.SOCKS4
        if normalized in ("SOCKS5", "SOCKS5H"):
            return cls.SOCKS5
        raise ValueError(f"Unsupported proxy protocol: {value!r}")

    @property
    def scheme(self) -> str:
        return self.value.lower()


@dataclass(frozen=True)
class ProxyTarget:
    host: str
    port: int
    protocol: ProxyProtocol = ProxyProtocol.HTTP
    username: Optional[str] = None
    password: Optional[str] = None

    @property
    def url(self) -> str:
        auth = ""
        if self.username is not None:
            pw = self.password or ""
            auth = f"{self.username}:{pw}@"
        return f"{self.protocol.scheme}://{auth}{self.host}:{self.port}"

    @property
    def address(self) -> str:
        return f"{self.host}:{self.port}"


@dataclass
class ProxyTestResult:
    host: str
    port: int
    protocol: str
    is_working: bool
    quality_score: int
    avg_response_time_ms: Optional[float]
    min_response_time_ms: Optional[float]
    max_response_time_ms: Optional[float]
    latency_jitter_ms: float
    successful_checks: int
    total_checks: int
    stability_ratio: float
    status_code: Optional[int] = None
    anonymity: str = "Unknown"
    error: Optional[str] = None
    checked_at_epoch: float = field(default_factory=time.time)


def calculate_quality_score(
    response_time_ms: Optional[float],
    successful_checks: int,
    total_checks: int,
    latency_jitter_ms: float = 0.0,
    max_acceptable_ms: float = 5000.0,
) -> int:
    """
    Calculate a normalized proxy quality score in the range [0, 100]
    based on response time and connection stability.

    Weight breakdown:
      - Response time score (0-50 pts):
          <= 150ms achieves full 50 pts; linearly decays toward 0 at max_acceptable_ms.
      - Connection stability score (0-50 pts):
          - Probe success ratio (0-38 pts): successful_checks / total_checks.
          - Latency consistency / low jitter (0-12 pts): rewards steady response times.
    """
    if total_checks <= 0 or successful_checks <= 0 or response_time_ms is None:
        return 0

    clamped_success = max(0, min(successful_checks, total_checks))
    success_ratio = clamped_success / float(total_checks)

    # 1. Response Time Component (0 - 50 points)
    ideal_ms = 150.0
    if response_time_ms <= ideal_ms:
        speed_score = 50.0
    elif response_time_ms >= max_acceptable_ms:
        speed_score = 0.0
    else:
        span = max(1.0, max_acceptable_ms - ideal_ms)
        speed_score = 50.0 * (1.0 - (response_time_ms - ideal_ms) / span)

    # 2. Connection Stability Component (0 - 50 points)
    reliability_score = 38.0 * success_ratio

    # Jitter relative to latency: lower jitter = higher stability points
    baseline = max(response_time_ms, 100.0)
    jitter_ratio = min(1.0, max(0.0, latency_jitter_ms / baseline))
    consistency_score = 12.0 * (1.0 - jitter_ratio) * success_ratio

    total_score = round(speed_score + reliability_score + consistency_score)
    return max(0, min(100, int(total_score)))


def parse_proxy_line(
    raw_line: str,
    default_protocol: ProxyProtocol = ProxyProtocol.HTTP,
) -> Optional[ProxyTarget]:
    """
    Parse proxy strings in formats:
      - ip:port
      - protocol://ip:port
      - protocol://user:pass@ip:port
    """
    line = raw_line.strip()
    if not line or line.startswith("#"):
        return None

    if "://" in line:
        parsed = urlparse(line)
        if not parsed.hostname or not parsed.port:
            return None
        protocol = ProxyProtocol.parse(parsed.scheme)
        return ProxyTarget(
            host=parsed.hostname,
            port=parsed.port,
            protocol=protocol,
            username=parsed.username,
            password=parsed.password,
        )

    parts = line.split(":")
    if len(parts) != 2:
        return None
    host, port_str = parts[0].strip(), parts[1].strip()
    if not host or not port_str.isdigit():
        return None
    port = int(port_str)
    if not (1 <= port <= 65535):
        return None
    return ProxyTarget(host=host, port=port, protocol=default_protocol)


async def load_proxies_from_file(
    filepath: str | Path,
    default_protocol: ProxyProtocol = ProxyProtocol.HTTP,
) -> List[ProxyTarget]:
    """Asynchronously read and deduplicate proxy targets from a text file using aiofiles."""
    seen: set[tuple[str, int, ProxyProtocol]] = set()
    targets: List[ProxyTarget] = []

    async with aiofiles.open(filepath, mode="r", encoding="utf-8") as handle:
        async for line in handle:
            target = parse_proxy_line(line, default_protocol=default_protocol)
            if target is None:
                continue
            key = (target.host, target.port, target.protocol)
            if key not in seen:
                seen.add(key)
                targets.append(target)

    return targets


async def export_results_json(
    results: Iterable[ProxyTestResult],
    filepath: str | Path,
) -> None:
    """Asynchronously export proxy test results to JSON using aiofiles."""
    payload = [asdict(item) for item in results]
    serialized = json.dumps(payload, indent=2)
    async with aiofiles.open(filepath, mode="w", encoding="utf-8") as handle:
        await handle.write(serialized)


async def export_results_csv(
    results: Iterable[ProxyTestResult],
    filepath: str | Path,
) -> None:
    """Asynchronously export proxy test results to CSV using aiofiles."""
    buffer = io.StringIO()
    fieldnames = [
        "host",
        "port",
        "protocol",
        "is_working",
        "quality_score",
        "avg_response_time_ms",
        "min_response_time_ms",
        "max_response_time_ms",
        "latency_jitter_ms",
        "successful_checks",
        "total_checks",
        "stability_ratio",
        "status_code",
        "anonymity",
        "error",
        "checked_at_epoch",
    ]
    writer = csv.DictWriter(buffer, fieldnames=fieldnames)
    writer.writeheader()
    for item in results:
        writer.writerow(asdict(item))

    async with aiofiles.open(filepath, mode="w", encoding="utf-8", newline="") as handle:
        await handle.write(buffer.getvalue())


class MultiThreadedProxyTester:
    """
    Hybrid multi-threaded + asyncio proxy verification engine.

    Spawns `num_threads` OS worker threads via ThreadPoolExecutor, where each thread
    drives its own dedicated asyncio event loop and semaphore-bounded aiohttp probes.
    Supports HTTP, SOCKS4, and SOCKS5 proxies.
    """

    def __init__(
        self,
        test_url: str = "https://httpbin.org/ip",
        timeout_seconds: float = 5.0,
        probes_per_proxy: int = 3,
        num_threads: int = 4,
        concurrency_per_thread: int = 50,
        user_agent: str = "ProxyHunter-Tester/1.0",
    ) -> None:
        self.test_url = test_url
        self.timeout_seconds = timeout_seconds
        self.probes_per_proxy = max(1, probes_per_proxy)
        self.num_threads = max(1, num_threads)
        self.concurrency_per_thread = max(1, concurrency_per_thread)
        self.user_agent = user_agent

    async def _single_probe(self, proxy: ProxyTarget) -> tuple[bool, Optional[float], Optional[int], str, Optional[str]]:
        """Execute a single HTTP request through an HTTP, SOCKS4, or SOCKS5 proxy."""
        timeout = aiohttp.ClientTimeout(total=self.timeout_seconds)
        headers = {"User-Agent": self.user_agent}
        start = time.perf_counter()

        try:
            if proxy.protocol in (ProxyProtocol.SOCKS4, ProxyProtocol.SOCKS5):
                connector = ProxyConnector.from_url(proxy.url, rdns=(proxy.protocol == ProxyProtocol.SOCKS5))
                async with aiohttp.ClientSession(connector=connector, timeout=timeout, headers=headers) as session:
                    async with session.get(self.test_url, allow_redirects=True) as resp:
                        body = await resp.text(errors="ignore")
                        elapsed_ms = (time.perf_counter() - start) * 1000.0
                        ok = 200 <= resp.status < 400
                        anonymity = self._infer_anonymity(body, proxy.host)
                        return ok, elapsed_ms, resp.status, anonymity, None if ok else f"HTTP {resp.status}"
            else:
                async with aiohttp.ClientSession(timeout=timeout, headers=headers) as session:
                    async with session.get(self.test_url, proxy=proxy.url, allow_redirects=True) as resp:
                        body = await resp.text(errors="ignore")
                        elapsed_ms = (time.perf_counter() - start) * 1000.0
                        ok = 200 <= resp.status < 400
                        anonymity = self._infer_anonymity(body, proxy.host)
                        return ok, elapsed_ms, resp.status, anonymity, None if ok else f"HTTP {resp.status}"
        except asyncio.TimeoutError:
            return False, None, None, "Unknown", f"Timeout after {self.timeout_seconds:.1f}s"
        except Exception as exc:
            return False, None, None, "Unknown", str(exc) or exc.__class__.__name__

    @staticmethod
    def _infer_anonymity(response_body: str, proxy_host: str) -> str:
        lower = response_body.lower()
        if "x-forwarded-for" in lower or "via" in lower or "proxy-connection" in lower:
            return "Transparent"
        if proxy_host and proxy_host in response_body:
            return "Anonymous"
        return "Elite"

    async def test_proxy_async(self, proxy: ProxyTarget) -> ProxyTestResult:
        """Run `probes_per_proxy` sequential probes to measure speed and connection stability."""
        latencies: List[float] = []
        last_status: Optional[int] = None
        last_error: Optional[str] = None
        anonymity = "Unknown"
        successful = 0

        for _ in range(self.probes_per_proxy):
            ok, elapsed_ms, status, detected_anon, err = await self._single_probe(proxy)
            if ok and elapsed_ms is not None:
                successful += 1
                latencies.append(elapsed_ms)
                last_status = status
                if detected_anon != "Unknown":
                    anonymity = detected_anon
            else:
                last_error = err

        avg_ms = statistics.fmean(latencies) if latencies else None
        min_ms = min(latencies) if latencies else None
        max_ms = max(latencies) if latencies else None
        jitter_ms = statistics.pstdev(latencies) if len(latencies) > 1 else 0.0
        stability = successful / float(self.probes_per_proxy)
        score = calculate_quality_score(
            response_time_ms=avg_ms,
            successful_checks=successful,
            total_checks=self.probes_per_proxy,
            latency_jitter_ms=jitter_ms,
            max_acceptable_ms=self.timeout_seconds * 1000.0,
        )

        return ProxyTestResult(
            host=proxy.host,
            port=proxy.port,
            protocol=proxy.protocol.value,
            is_working=successful > 0,
            quality_score=score,
            avg_response_time_ms=round(avg_ms, 2) if avg_ms is not None else None,
            min_response_time_ms=round(min_ms, 2) if min_ms is not None else None,
            max_response_time_ms=round(max_ms, 2) if max_ms is not None else None,
            latency_jitter_ms=round(jitter_ms, 2),
            successful_checks=successful,
            total_checks=self.probes_per_proxy,
            stability_ratio=round(stability, 3),
            status_code=last_status,
            anonymity=anonymity,
            error=None if successful > 0 else last_error,
        )

    async def _run_batch_async(
        self,
        batch: List[ProxyTarget],
        on_result: Optional[Callable[[ProxyTestResult], None]] = None,
    ) -> List[ProxyTestResult]:
        semaphore = asyncio.Semaphore(self.concurrency_per_thread)

        async def _guarded_test(target: ProxyTarget) -> ProxyTestResult:
            async with semaphore:
                result = await self.test_proxy_async(target)
                if on_result is not None:
                    on_result(result)
                return result

        return list(await asyncio.gather(*(_guarded_test(p) for p in batch)))

    def _run_batch_in_thread(
        self,
        batch: List[ProxyTarget],
        on_result: Optional[Callable[[ProxyTestResult], None]] = None,
    ) -> List[ProxyTestResult]:
        loop = asyncio.new_event_loop()
        try:
            asyncio.set_event_loop(loop)
            return loop.run_until_complete(self._run_batch_async(batch, on_result=on_result))
        finally:
            loop.close()

    def test_proxies(
        self,
        proxies: List[ProxyTarget],
        on_result: Optional[Callable[[ProxyTestResult], None]] = None,
    ) -> List[ProxyTestResult]:
        """Partition proxies across worker threads and return sorted results by quality_score."""
        if not proxies:
            return []

        worker_count = min(self.num_threads, len(proxies))
        chunks: List[List[ProxyTarget]] = [proxies[i::worker_count] for i in range(worker_count)]
        results: List[ProxyTestResult] = []

        with ThreadPoolExecutor(max_workers=worker_count, thread_name_prefix="proxy-tester") as executor:
            futures = [
                executor.submit(self._run_batch_in_thread, chunk, on_result)
                for chunk in chunks
                if chunk
            ]
            for future in as_completed(futures):
                results.extend(future.result())

        results.sort(key=lambda r: (r.is_working, r.quality_score), reverse=True)
        return results


async def run_file_pipeline(
    input_file: str,
    output_file: str,
    default_protocol: ProxyProtocol = ProxyProtocol.HTTP,
    test_url: str = "https://httpbin.org/ip",
    timeout_seconds: float = 5.0,
    probes_per_proxy: int = 3,
    num_threads: int = 4,
    concurrency_per_thread: int = 50,
) -> List[ProxyTestResult]:
    """Load proxies asynchronously with aiofiles, test across threads, and save CSV/JSON results."""
    targets = await load_proxies_from_file(input_file, default_protocol=default_protocol)
    tester = MultiThreadedProxyTester(
        test_url=test_url,
        timeout_seconds=timeout_seconds,
        probes_per_proxy=probes_per_proxy,
        num_threads=num_threads,
        concurrency_per_thread=concurrency_per_thread,
    )
    loop = asyncio.get_running_loop()
    results = await loop.run_in_executor(None, tester.test_proxies, targets)

    if output_file.lower().endswith(".csv"):
        await export_results_csv(results, output_file)
    else:
        await export_results_json(results, output_file)

    return results


def _main() -> None:
    parser = argparse.ArgumentParser(description="Multi-threaded aiohttp/aiofiles proxy tester")
    parser.add_argument("--input", required=True, help="Path to proxy list text file")
    parser.add_argument("--output", default="proxy_results.json", help="Output .json or .csv file")
    parser.add_argument("--protocol", default="HTTP", choices=["HTTP", "SOCKS4", "SOCKS5"])
    parser.add_argument("--url", default="https://httpbin.org/ip", help="Verification endpoint URL")
    parser.add_argument("--timeout", type=float, default=5.0, help="Request timeout in seconds")
    parser.add_argument("--probes", type=int, default=3, help="Stability probes per proxy")
    parser.add_argument("--threads", type=int, default=4, help="Worker thread count")
    parser.add_argument("--concurrency", type=int, default=50, help="Async tasks per thread")
    args = parser.parse_args()

    results = asyncio.run(
        run_file_pipeline(
            input_file=args.input,
            output_file=args.output,
            default_protocol=ProxyProtocol.parse(args.protocol),
            test_url=args.url,
            timeout_seconds=args.timeout,
            probes_per_proxy=args.probes,
            num_threads=args.threads,
            concurrency_per_thread=args.concurrency,
        )
    )
    working = sum(1 for r in results if r.is_working)
    print(f"Tested {len(results)} proxies: {working} working. Results written to {args.output}.")


if __name__ == "__main__":
    _main()
