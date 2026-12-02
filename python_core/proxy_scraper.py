"""
Multi-threaded concurrent proxy scraper, thread-safe proxy store, and real-time
dashboard analytics/export layer built on top of `python_core/proxy_tester.py`.

Architecture:
  1. `ThreadSafeProxyStore`: RLock-protected dictionary keyed by (host, port, protocol)
     supporting concurrent writes from scraper and validator threads, atomic score
     updates, location filtering, and consistent dashboard snapshots.
  2. `MultiThreadedProxyScraper`: ThreadPoolExecutor + per-thread asyncio/aiohttp
     workers that concurrently fetch and parse proxy feeds (HTTP, SOCKS4, SOCKS5).
  3. `DashboardSnapshot` & `ProxyDashboardService`: Real-time metrics schema,
     0-100 quality scoring based on latency & success rate, location filtering,
     and async/sync CSV & JSON exports.
"""

from __future__ import annotations

import asyncio
import csv
import io
import json
import re
import threading
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Callable, Dict, Iterable, List, Optional, Tuple

import aiofiles
import aiohttp

from proxy_tester import (
    MultiThreadedProxyTester,
    ProxyProtocol,
    ProxyTarget,
    ProxyTestResult,
    calculate_quality_score,
)

IP_PORT_REGEX = re.compile(r"\b((?:\d{1,3}\.){3}\d{1,3}):(\d{1,5})\b")


@dataclass(frozen=True)
class ScrapeSource:
    name: str
    url: str
    protocol: ProxyProtocol


DEFAULT_SCRAPE_SOURCES: List[ScrapeSource] = [
    ScrapeSource(
        name="TheSpeedX HTTP",
        url="https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/http.txt",
        protocol=ProxyProtocol.HTTP,
    ),
    ScrapeSource(
        name="TheSpeedX SOCKS4",
        url="https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/socks4.txt",
        protocol=ProxyProtocol.SOCKS4,
    ),
    ScrapeSource(
        name="TheSpeedX SOCKS5",
        url="https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/socks5.txt",
        protocol=ProxyProtocol.SOCKS5,
    ),
]


@dataclass
class ProxyRecord:
    """Dashboard & persistence schema for a scraped and/or validated proxy."""

    host: str
    port: int
    protocol: str
    country: str = "Unknown"
    country_code: str = "UN"
    city: str = ""
    anonymity: str = "Unknown"
    latency_ms: Optional[float] = None
    total_checks: int = 0
    successful_checks: int = 0
    success_rate: float = 0.0
    quality_score: int = 0
    is_working: bool = False
    is_pinned: bool = False
    source: str = "manual"
    last_checked_epoch: float = 0.0

    @property
    def key(self) -> Tuple[str, int, str]:
        return (self.host, self.port, self.protocol.upper())


@dataclass
class DashboardSnapshot:
    """Real-time aggregate performance schema for the proxy dashboard."""

    total_proxies: int
    working_proxies: int
    failed_proxies: int
    unchecked_proxies: int
    pinned_proxies: int
    overall_success_rate: float
    avg_latency_ms: Optional[float]
    avg_quality_score: float
    protocol_counts: Dict[str, int] = field(default_factory=dict)
    generated_at_epoch: float = field(default_factory=time.time)


class ThreadSafeProxyStore:
    """
    Thread-safe data structure storing ProxyRecord entries keyed by (host, port, protocol).
    Safe for concurrent access across multi-threaded scraper and validator workers.
    """

    def __init__(self) -> None:
        self._lock = threading.RLock()
        self._records: Dict[Tuple[str, int, str], ProxyRecord] = {}

    def put_if_absent(self, record: ProxyRecord) -> bool:
        with self._lock:
            if record.key not in self._records:
                self._records[record.key] = record
                return True
            return False

    def bulk_put_if_absent(self, records: Iterable[ProxyRecord]) -> int:
        added = 0
        with self._lock:
            for record in records:
                if record.key not in self._records:
                    self._records[record.key] = record
                    added += 1
        return added

    def record_validation_result(
        self,
        result: ProxyTestResult,
        country: Optional[str] = None,
        country_code: Optional[str] = None,
        city: Optional[str] = None,
    ) -> ProxyRecord:
        """Atomically merge a validation result and recompute 0-100 quality score."""
        key = (result.host, result.port, result.protocol.upper())
        with self._lock:
            existing = self._records.get(key) or ProxyRecord(
                host=result.host,
                port=result.port,
                protocol=result.protocol.upper(),
            )
            total_checks = existing.total_checks + result.total_checks
            successful_checks = existing.successful_checks + result.successful_checks
            success_rate = round(
                (successful_checks / float(total_checks)) * 100.0 if total_checks > 0 else 0.0,
                2,
            )
            score = calculate_quality_score(
                response_time_ms=result.avg_response_time_ms,
                successful_checks=successful_checks,
                total_checks=total_checks,
                latency_jitter_ms=result.latency_jitter_ms,
            )
            updated = ProxyRecord(
                host=existing.host,
                port=existing.port,
                protocol=existing.protocol,
                country=country or existing.country,
                country_code=country_code or existing.country_code,
                city=city if city is not None else existing.city,
                anonymity=result.anonymity if result.anonymity != "Unknown" else existing.anonymity,
                latency_ms=result.avg_response_time_ms,
                total_checks=total_checks,
                successful_checks=successful_checks,
                success_rate=success_rate,
                quality_score=score,
                is_working=result.is_working,
                is_pinned=existing.is_pinned,
                source=existing.source,
                last_checked_epoch=result.checked_at_epoch,
            )
            self._records[key] = updated
            return updated

    def snapshot(self) -> List[ProxyRecord]:
        with self._lock:
            items = list(self._records.values())
        items.sort(key=lambda r: (r.is_working, r.quality_score, -(r.latency_ms or 1e9)), reverse=True)
        return items

    def filter_by_location(
        self,
        location_query: str = "",
        only_working: bool = False,
    ) -> List[ProxyRecord]:
        query = location_query.strip().lower()
        records = self.snapshot()
        filtered: List[ProxyRecord] = []
        for rec in records:
            if only_working and not rec.is_working:
                continue
            if query and query != "all":
                haystack = f"{rec.country} {rec.country_code} {rec.city}".lower()
                if query not in haystack:
                    continue
            filtered.append(rec)
        return filtered

    def dashboard_snapshot(self) -> DashboardSnapshot:
        records = self.snapshot()
        working = [r for r in records if r.is_working]
        checked = [r for r in records if r.total_checks > 0]
        failed = [r for r in checked if not r.is_working]
        unchecked = [r for r in records if r.total_checks == 0]
        pinned = [r for r in records if r.is_pinned]

        total_attempts = sum(r.total_checks for r in checked)
        total_success = sum(r.successful_checks for r in checked)
        overall_rate = round(
            (total_success / float(total_attempts)) * 100.0 if total_attempts > 0 else 0.0,
            2,
        )
        latencies = [r.latency_ms for r in working if r.latency_ms is not None]
        avg_latency = round(sum(latencies) / len(latencies), 2) if latencies else None
        avg_quality = round(
            sum(r.quality_score for r in working) / len(working), 2
        ) if working else 0.0

        proto_counts: Dict[str, int] = {"HTTP": 0, "SOCKS4": 0, "SOCKS5": 0}
        for rec in working:
            proto = rec.protocol.upper()
            proto_counts[proto] = proto_counts.get(proto, 0) + 1

        return DashboardSnapshot(
            total_proxies=len(records),
            working_proxies=len(working),
            failed_proxies=len(failed),
            unchecked_proxies=len(unchecked),
            pinned_proxies=len(pinned),
            overall_success_rate=overall_rate,
            avg_latency_ms=avg_latency,
            avg_quality_score=avg_quality,
            protocol_counts=proto_counts,
        )


async def export_records_csv(records: Iterable[ProxyRecord], filepath: str | Path) -> None:
    """Asynchronously write dashboard proxy records to a CSV file."""
    buffer = io.StringIO()
    fieldnames = list(ProxyRecord.__dataclass_fields__.keys())
    writer = csv.DictWriter(buffer, fieldnames=fieldnames)
    writer.writeheader()
    for rec in records:
        writer.writerow(asdict(rec))

    async with aiofiles.open(filepath, mode="w", encoding="utf-8", newline="") as handle:
        await handle.write(buffer.getvalue())


async def export_records_json(records: Iterable[ProxyRecord], filepath: str | Path) -> None:
    """Asynchronously write dashboard proxy records to a JSON file."""
    payload = [asdict(rec) for rec in records]
    serialized = json.dumps(payload, indent=2)
    async with aiofiles.open(filepath, mode="w", encoding="utf-8") as handle:
        await handle.write(serialized)


class MultiThreadedProxyScraper:
    """Concurrently scrapes proxy sources across worker threads and stores unique targets."""

    def __init__(
        self,
        store: ThreadSafeProxyStore,
        num_threads: int = 4,
        timeout_seconds: float = 15.0,
    ) -> None:
        self.store = store
        self.num_threads = max(1, num_threads)
        self.timeout_seconds = timeout_seconds

    async def _scrape_single_source_async(self, source: ScrapeSource) -> int:
        timeout = aiohttp.ClientTimeout(total=self.timeout_seconds)
        headers = {"User-Agent": "ProxyHunter-Scraper/1.0"}
        parsed_records: List[ProxyRecord] = []

        async with aiohttp.ClientSession(timeout=timeout, headers=headers) as session:
            async with session.get(source.url) as response:
                if response.status != 200:
                    return 0
                body = await response.text(errors="ignore")
                for host, port_str in IP_PORT_REGEX.findall(body):
                    port = int(port_str)
                    if 1 <= port <= 65535:
                        parsed_records.append(
                            ProxyRecord(
                                host=host,
                                port=port,
                                protocol=source.protocol.value,
                                source=source.name,
                            )
                        )

        return self.store.bulk_put_if_absent(parsed_records)

    def _scrape_chunk_in_thread(self, sources: List[ScrapeSource]) -> int:
        loop = asyncio.new_event_loop()
        try:
            asyncio.set_event_loop(loop)

            async def _run() -> int:
                counts = await asyncio.gather(
                    *(self._scrape_single_source_async(src) for src in sources),
                    return_exceptions=True,
                )
                return sum(c for c in counts if isinstance(c, int))

            return loop.run_until_complete(_run())
        finally:
            loop.close()

    def scrape_concurrently(self, sources: Optional[List[ScrapeSource]] = None) -> int:
        active_sources = sources or DEFAULT_SCRAPE_SOURCES
        if not active_sources:
            return 0

        workers = min(self.num_threads, len(active_sources))
        chunks = [active_sources[i::workers] for i in range(workers)]
        total_added = 0

        with ThreadPoolExecutor(max_workers=workers, thread_name_prefix="proxy-scraper") as executor:
            futures = [executor.submit(self._scrape_chunk_in_thread, chunk) for chunk in chunks if chunk]
            for future in as_completed(futures):
                total_added += future.result()

        return total_added


class ProxyPipelineOrchestrator:
    """
    End-to-end multi-threaded architecture combining concurrent scraping,
    HTTP/SOCKS4/SOCKS5 validation, thread-safe storage, and dashboard analytics/export.
    """

    def __init__(
        self,
        scraper_threads: int = 4,
        tester_threads: int = 4,
        concurrency_per_thread: int = 50,
        test_url: str = "https://httpbin.org/ip",
        timeout_seconds: float = 5.0,
    ) -> None:
        self.store = ThreadSafeProxyStore()
        self.scraper = MultiThreadedProxyScraper(
            store=self.store,
            num_threads=scraper_threads,
        )
        self.tester = MultiThreadedProxyTester(
            test_url=test_url,
            timeout_seconds=timeout_seconds,
            num_threads=tester_threads,
            concurrency_per_thread=concurrency_per_thread,
        )

    def run_scrape_and_validate(
        self,
        sources: Optional[List[ScrapeSource]] = None,
        max_to_test: Optional[int] = None,
        on_proxy_tested: Optional[Callable[[ProxyRecord, DashboardSnapshot], None]] = None,
    ) -> DashboardSnapshot:
        self.scraper.scrape_concurrently(sources)
        candidates = self.store.snapshot()
        if max_to_test is not None:
            candidates = candidates[:max_to_test]

        targets = [
            ProxyTarget(
                host=rec.host,
                port=rec.port,
                protocol=ProxyProtocol.parse(rec.protocol),
            )
            for rec in candidates
        ]

        def _handle_result(res: ProxyTestResult) -> None:
            updated = self.store.record_validation_result(res)
            if on_proxy_tested is not None:
                on_proxy_tested(updated, self.store.dashboard_snapshot())

        self.tester.test_proxies(targets, on_result=_handle_result)
        return self.store.dashboard_snapshot()
