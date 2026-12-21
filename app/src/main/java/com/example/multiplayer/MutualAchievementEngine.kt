package com.example.multiplayer

/**
 * Computes research-backed, contribution-driven mutual achievements strictly from the
 * historical multiplayer sessions shared between the viewer and the viewed player.
 */
object MutualAchievementEngine {

    fun compute(
        partnerName: String,
        sessions: List<MutualSessionEntity>,
        maxPossibleBars: Int = 8
    ): List<MutualAchievement> {
        val onBeatSelf = sessions.sumOf { it.onBeatPairingsSelf }
        val onBeatPartner = sessions.sumOf { it.onBeatPairingsPartner }
        val onBeatTotal = onBeatSelf + onBeatPartner

        val bloomsSelf = sessions.sumOf { it.bloomsSelf }
        val bloomsPartner = sessions.sumOf { it.bloomsPartner }
        val assistsSelf = sessions.sumOf { it.assistsSelf }
        val assistsPartner = sessions.sumOf { it.assistsPartner }
        val coopBloomsTotal = assistsSelf + assistsPartner + bloomsSelf + bloomsPartner

        val selfBars = sessions.flatMap { parseCsvInts(it.selfBarsCsv) }.toSet()
        val partnerBars = sessions.flatMap { parseCsvInts(it.partnerBarsCsv) }.toSet()
        val combinedBars = sessions.flatMap { parseCsvInts(it.barsUsedCsv) }.toSet()
        val barTarget = maxPossibleBars.coerceIn(4, 8)

        val cleanSessions = sessions.count { it.cleanSyncPct >= 95 }
        val cleanSelfAvg = if (sessions.isEmpty()) 0 else sessions.map { it.cleanSyncPct }.average().toInt()

        val maxChainBest = sessions.maxOfOrNull { it.maxHarmonicChain } ?: 0
        val chainSelfShare = sessions.count { it.maxHarmonicChain >= 3 && it.bloomsSelf > 0 }
        val chainPartnerShare = sessions.count { it.maxHarmonicChain >= 3 && it.bloomsPartner > 0 }

        val bellAlternations = sessions.sumOf { it.bellAlternations }
        val bellSelfEst = (bellAlternations + 1) / 2
        val bellPartnerEst = bellAlternations / 2

        val totalMinutes = sessions.sumOf { it.durationSec } / 60
        val roleSelf = if (onBeatSelf >= assistsSelf) "Pulse" else "Guide"
        val rolePartner = if (onBeatPartner >= assistsPartner) "Pulse" else "Guide"

        val mentorCount = sessions.count { it.partnerPersonalBestHelped }
        val newBarAdoptedCount = sessions.count { it.selfNewBarAdopted }

        return listOf(
            MutualAchievement(
                id = "twin_waves",
                title = "Twin Waves",
                description = "Tap ripples together inside the same musical beat window.",
                unlocked = onBeatTotal >= 12,
                progressCurrent = onBeatTotal.coerceAtMost(12),
                progressTarget = 12,
                selfContributionLabel = "You $onBeatSelf",
                partnerContributionLabel = "$partnerName $onBeatPartner",
                selfContributionValue = onBeatSelf,
                partnerContributionValue = onBeatPartner
            ),
            MutualAchievement(
                id = "living_canopy",
                title = "Living Canopy",
                description = "Bloom flowers together by passing seeds with mutual assists.",
                unlocked = coopBloomsTotal >= 10,
                progressCurrent = coopBloomsTotal.coerceAtMost(10),
                progressTarget = 10,
                selfContributionLabel = "You $bloomsSelf • $assistsSelf ast",
                partnerContributionLabel = "$partnerName $bloomsPartner • $assistsPartner ast",
                selfContributionValue = bloomsSelf + assistsSelf,
                partnerContributionValue = bloomsPartner + assistsPartner
            ),
            MutualAchievement(
                id = "counterpoint_keepers",
                title = "Counterpoint Keepers",
                description = "Own and perform distinct musical bars together across sessions.",
                unlocked = combinedBars.size >= barTarget,
                progressCurrent = combinedBars.size.coerceAtMost(barTarget),
                progressTarget = barTarget,
                selfContributionLabel = "You ${selfBars.size} bars",
                partnerContributionLabel = "$partnerName ${partnerBars.size} bars",
                selfContributionValue = selfBars.size,
                partnerContributionValue = partnerBars.size
            ),
            MutualAchievement(
                id = "unbroken_pulse",
                title = "Unbroken Pulse",
                description = "Finish sessions together with clean peer sync (≥95% uptime).",
                unlocked = cleanSessions >= 3,
                progressCurrent = cleanSessions.coerceAtMost(3),
                progressTarget = 3,
                selfContributionLabel = "Avg sync $cleanSelfAvg%",
                partnerContributionLabel = "$cleanSessions clean runs",
                selfContributionValue = cleanSelfAvg,
                partnerContributionValue = cleanSessions * 33
            ),
            MutualAchievement(
                id = "golden_cadence",
                title = "Golden Cadence",
                description = "Reach a 3+ harmonic bloom chain with input from both players.",
                unlocked = maxChainBest >= 3 && chainSelfShare > 0 && chainPartnerShare > 0,
                progressCurrent = maxChainBest.coerceAtMost(3),
                progressTarget = 3,
                selfContributionLabel = "You $chainSelfShare chains",
                partnerContributionLabel = "$partnerName $chainPartnerShare chains",
                selfContributionValue = chainSelfShare,
                partnerContributionValue = chainPartnerShare
            ),
            MutualAchievement(
                id = "echo_chorus",
                title = "Echo Chorus",
                description = "Ring resonance bells in alternating turns inside a chord cycle.",
                unlocked = bellAlternations >= 6,
                progressCurrent = bellAlternations.coerceAtMost(6),
                progressTarget = 6,
                selfContributionLabel = "You $bellSelfEst hits",
                partnerContributionLabel = "$partnerName $bellPartnerEst hits",
                selfContributionValue = bellSelfEst,
                partnerContributionValue = bellPartnerEst
            ),
            MutualAchievement(
                id = "deep_currents",
                title = "Deep Currents",
                description = "Spend synchronized time jamming together in the same pond.",
                unlocked = totalMinutes >= 10,
                progressCurrent = totalMinutes.coerceAtMost(10),
                progressTarget = 10,
                selfContributionLabel = "You • $roleSelf",
                partnerContributionLabel = "$partnerName • $rolePartner",
                selfContributionValue = (onBeatSelf + assistsSelf).coerceAtLeast(if (sessions.isNotEmpty()) 1 else 0),
                partnerContributionValue = (onBeatPartner + assistsPartner).coerceAtLeast(if (sessions.isNotEmpty()) 1 else 0)
            ),
            MutualAchievement(
                id = "passing_lantern",
                title = "Passing the Lantern",
                description = "Adopt a fresh bar slot while helping your partner reach a new best.",
                unlocked = mentorCount >= 1 && newBarAdoptedCount >= 1,
                progressCurrent = (mentorCount.coerceAtMost(1) + newBarAdoptedCount.coerceAtMost(1)),
                progressTarget = 2,
                selfContributionLabel = "New bars $newBarAdoptedCount",
                partnerContributionLabel = "Best helped $mentorCount",
                selfContributionValue = newBarAdoptedCount,
                partnerContributionValue = mentorCount
            )
        )
    }

    private fun parseCsvInts(csv: String): List<Int> =
        csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
}
