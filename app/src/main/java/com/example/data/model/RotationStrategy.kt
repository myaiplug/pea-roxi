package com.example.data.model

enum class RotationStrategy(
    val id: String,
    val title: String,
    val shortName: String,
    val description: String
) {
    RANDOM(
        id = "random",
        title = "Random Rotation",
        shortName = "Random",
        description = "Disperses connections at random across proxies to distribute load unpredictably."
    ),
    SEQUENTIAL(
        id = "sequential",
        title = "Sequential (Round-Robin)",
        shortName = "Sequential",
        description = "Cycles step-by-step through the proxy pool in strict, predictable round-robin order."
    ),
    QUALITY_BASED(
        id = "quality_based",
        title = "Quality-Based Prioritization",
        shortName = "Quality-Based",
        description = "Prioritizes proxies with the highest score (0-100), fastest latency, and elite anonymity."
    )
}
