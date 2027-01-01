package com.music.vivi.playback

import com.music.vivi.constants.CrossfadeCurve
import com.music.vivi.constants.TransitionMode
import com.music.vivi.constants.TransitionStyle
import com.music.vivi.playback.analysis.TrackAnalysis
import org.junit.Assert.*
import org.junit.Test

class CrossfadeMathTest {
    @Test
    fun durationMatchesTheDisplayedSecondsForNewAndLegacyValues() {
        for (seconds in 1..15) {
            assertEquals(seconds, CrossfadeMath.durationSeconds(seconds.toFloat()))
        }
        assertEquals(6, CrossfadeMath.durationSeconds(6.6f))
        assertEquals(1, CrossfadeMath.durationSeconds(0f))
        assertEquals(15, CrossfadeMath.durationSeconds(16f))
    }

    @Test
    fun beatMatchingPreservesTheSelectedFadeTime() {
        for (tempo in listOf(0.97f, 1f, 1.03f)) {
            val step = (100 * tempo).toLong()
            var progress = 0f
            for (tick in 1..60) {
                progress = CrossfadeMath.progress(progress, step, 6000, 6000L - tick * 100, tempo)
                assertEquals(tick / 60f, progress, 0.0001f)
            }
        }
    }

    @Test
    fun smartMixStaysCloseToAllFourCurvesEvenDuringSilence() {
        val quiet = MixMeter()
        val loud = MixMeter()
        val soft = MixMeter()
        repeat(50) {
            quiet.sample(0, 100)
            loud.sample(8000, 100)
            soft.sample(800, 100)
        }
        assertEquals(0f, CrossfadeMath.balance(loud, soft, normalized = true), 0f)
        assertEquals(0f, CrossfadeMath.balance(quiet, quiet, normalized = false), 0f)
        val intro = CrossfadeMath.balance(loud, quiet, normalized = false)
        val outro = CrossfadeMath.balance(quiet, loud, normalized = false)
        assertTrue(intro > 0f && outro < 0f)
        val trim = CrossfadeMath.balance(loud, soft, normalized = false)
        assertTrue(trim < 0f)
        for (curve in CrossfadeCurve.entries) {
            for (bias in listOf(intro, outro, trim, 0f)) {
                for (tick in 0..100) {
                    val outGain = curve.fadeOut(tick / 100f)
                    val inGain = curve.fadeIn(tick / 100f)
                    val outAdjusted = CrossfadeMath.gain(outGain, inGain, bias)
                    val inAdjusted = CrossfadeMath.gain(inGain, outGain, -bias)
                    assertTrue(outAdjusted in 0f..1f && inAdjusted in 0f..1f)
                    val tolerance = if (tick == 0 || tick == 100 || bias == 0f) 0.0001f else 0.04f
                    assertEquals(outGain, outAdjusted, tolerance)
                    assertEquals(inGain, inAdjusted, tolerance)
                }
            }
        }
    }

    @Test
    fun bufferingEasesBackAndResumesFromTheSamePoint() {
        val first = CrossfadeMath.stallMix(0f, true, 25, 3000f)
        assertEquals(0.1f, first, 0.0001f)
        assertEquals(1f, CrossfadeMath.stallMix(first, true, 300, 2700f), 0f)
        assertEquals(0.9f, CrossfadeMath.stallMix(1f, false, 25, 2675f), 0.0001f)
        assertEquals(0.5f, CrossfadeMath.stallMix(1f, false, 25, 25f), 0.0001f)
        assertEquals(0f, CrossfadeMath.stallMix(0.5f, false, 25, 0f), 0f)
        val held = CrossfadeMath.progress(0.5f, 0, 6000, 2000)
        assertEquals(0.5f, held, 0f)
        assertEquals(0.505f, CrossfadeMath.progress(held, 20, 6000, 1980), 0.0001f)
    }

    @Test
    fun gaplessRequiresSameAlbumAndConsecutiveKnownTracks() {
        val a = AlbumTrack("abc", "Live", "Band", 1)
        assertTrue(CrossfadeMath.gapless(a, a.copy(number = 2)))
        assertFalse(CrossfadeMath.gapless(a, a.copy(number = 3)))
        assertFalse(CrossfadeMath.gapless(a, a.copy(id = "other", number = 2)))
        assertFalse(CrossfadeMath.gapless(a, a.copy(id = null, artist = "Other", number = null)))
        assertTrue(CrossfadeMath.gapless(a, a.copy(id = null, number = null)))
    }

    @Test
    fun protectBothTracksAndAllowUnknownIncomingDuration() {
        assertEquals(2000L, CrossfadeMath.window(6000, 6000, 180000))
        assertEquals(1000L, CrossfadeMath.window(6000, 180000, 3000))
        assertEquals(6000L, CrossfadeMath.window(6000, 180000, -1))
    }

    @Test
    fun recalculateAtPlaybackSpeed() {
        assertEquals(250L, CrossfadeMath.waitMs(6500, 6000, 2f))
        assertEquals(1000L, CrossfadeMath.waitMs(6500, 6000, 0.5f))
        assertEquals(16L, CrossfadeMath.waitMs(5800, 6000, 1f))
    }

    @Test
    fun pauseAndLateRecovery() {
        assertEquals(0.4f, CrossfadeMath.progress(0.4f, 0, 6000, 3000), 0f)
        var progress = 0f
        for (left in 990L downTo 0L step 10) {
            val next = CrossfadeMath.progress(progress, 10, 6000, left)
            assertTrue(next in progress..1f)
            progress = next
        }
        assertEquals(1f, progress, 0f)
    }

    @Test
    fun fiveSecondFadeKeepsOutgoingGainUntilIncomingAudioAdvances() {
        for (curve in CrossfadeCurve.entries) {
            var progress = 0f
            var gain = 1f
            for (elapsed in 0L..4900L step 20) {
                val left = CrossfadeMath.untilHandoff(5000 - elapsed, 1f)
                // Simulate a ready player whose playback clock takes 200 ms to start.
                val step = if (elapsed <= 200L) 0L else 20L
                progress = CrossfadeMath.progress(progress, step, 5000, left)
                val next = curve.fadeOut(progress)
                if (elapsed <= 200L) assertEquals(1f, next, 0f)
                assertTrue(gain - next in 0f..0.03f)
                gain = next
            }
            assertEquals(0f, gain, 0.0001f)
            assertEquals(1f, curve.fadeIn(progress), 0.0001f)
        }
    }

    @Test
    fun handoffPrecedesQueueAdvanceAtDifferentSpeeds() {
        assertEquals(4950L, CrossfadeMath.untilHandoff(5000, 0.5f))
        assertEquals(4900L, CrossfadeMath.untilHandoff(5000, 1f))
        assertEquals(4800L, CrossfadeMath.untilHandoff(5000, 2f))
        assertEquals(0L, CrossfadeMath.untilHandoff(80, 2f))
    }

    @Test
    fun stallTimeoutAndBoundaryFallback() {
        assertFalse(CrossfadeMath.abortStall(3999, 500, false))
        assertTrue(CrossfadeMath.abortStall(4000, 500, false))
        assertTrue(CrossfadeMath.abortStall(100, 140, false))
        assertTrue(CrossfadeMath.abortStall(0, 500, true))
    }

    @Test
    fun detectPulsesThenDropBeatOnSilence() {
        val meter = MixMeter()
        repeat(5) {
            repeat(480) { meter.sample(12000, 48000) }
            repeat(49 * 480) { meter.sample(0, 48000) }
        }
        assertEquals(500L, meter.beat?.period)
        assertEquals(490L, meter.quietMs)
        repeat(48000) { meter.sample(0, 48000) }
        assertNull(meter.beat)
        meter.sample(10000, 100)
        assertEquals(0L, meter.quietMs)
    }

    @Test
    fun onlyNudgeCompatibleRhythms() {
        val beat = Beat(500, 100)
        assertEquals(1f, CrossfadeMath.beatSpeed(beat, null), 0f)
        assertEquals(1f, CrossfadeMath.beatSpeed(beat, Beat(700, 100)), 0f)
        assertEquals(1f, CrossfadeMath.beatSpeed(beat, beat), 0f)
        assertEquals(1.03f, CrossfadeMath.beatSpeed(beat, Beat(500, 0)), 0.0001f)
    }

    @Test
    fun adaptiveWindowFallsBackAndBoundsAnalyzedTracks() {
        assertEquals(
            6000L,
            CrossfadeMath.adaptiveWindow(6000L, 180_000L, 180_000L, null, null),
        )
        val out =
            TrackAnalysis(
                songId = "out",
                durationMs = 180_000L,
                firstSoundMs = 0L,
                lastSoundMs = 178_000L,
                outroStartMs = 169_000L,
                fadeOutMs = 9_000L,
                quietIntroMs = 0L,
            )
        val incoming =
            TrackAnalysis(
                songId = "in",
                durationMs = 180_000L,
                firstSoundMs = 500L,
                lastSoundMs = 179_000L,
                outroStartMs = null,
                fadeOutMs = 0L,
                quietIntroMs = 4_000L,
            )
        assertEquals(
            9_000L,
            CrossfadeMath.adaptiveWindow(6000L, 180_000L, 180_000L, out, incoming),
        )
        assertEquals(
            12_000L,
            CrossfadeMath.adaptiveWindow(
                6000L,
                180_000L,
                180_000L,
                out.copy(fadeOutMs = 20_000L),
                null,
            ),
        )
        assertEquals(
            3_000L,
            CrossfadeMath.adaptiveWindow(6000L, 9_000L, 180_000L, out, incoming),
        )
    }

    @Test
    fun fullScaleClampsOnlyWhenOverlapExceedsOne() {
        assertEquals(0.4f to 0.5f, CrossfadeMath.fullScale(0.4f, 0.5f))
        val (outClamped, inClamped) = CrossfadeMath.fullScale(0.8f, 0.8f)
        assertEquals(0.5f, outClamped, 0.0001f)
        assertEquals(0.5f, inClamped, 0.0001f)
        assertEquals(1f, outClamped + inClamped, 0.0001f)
    }

    @Test
    fun beatFromAnalysisRejectsLowConfidenceAndProjectsAge() {
        val lowConf =
            TrackAnalysis(
                songId = "low",
                durationMs = 180_000L,
                firstSoundMs = 0L,
                lastSoundMs = 180_000L,
                bpm = 120f,
                bpmConfidence = 0.2f,
                firstBeatOffsetMs = 100L,
            )
        assertEquals(null, CrossfadeMath.beatFromAnalysis(lowConf, 600L))
        val highConf = lowConf.copy(bpmConfidence = 0.8f)
        val beat = CrossfadeMath.beatFromAnalysis(highConf, 750L)
        assertEquals(Beat(period = 500L, age = 150L), beat)
    }

    @Test
    fun beatSpeedWithAnalysisMatchesOfflineBpmAndFoldsOctaves() {
        val out =
            TrackAnalysis(
                songId = "out",
                durationMs = 180_000L,
                firstSoundMs = 0L,
                lastSoundMs = 180_000L,
                bpm = 120f,
                bpmConfidence = 0.9f,
                firstBeatOffsetMs = 0L,
            )
        val closeIn = out.copy(songId = "in", bpm = 116f)
        val speed =
            CrossfadeMath.beatSpeedWithAnalysis(
                liveOut = null,
                liveIn = null,
                outAnalysis = out,
                outPositionMs = 10_000L,
                inAnalysis = closeIn,
                inPositionMs = 0L,
            )
        assertTrue(speed in 1.02f..1.06f)

        // Half-time incoming (60 BPM) should fold to 120 BPM rather than returning 1f.
        val halfIn = out.copy(songId = "half", bpm = 60f)
        val halfSpeed =
            CrossfadeMath.beatSpeedWithAnalysis(
                liveOut = null,
                liveIn = null,
                outAnalysis = out,
                outPositionMs = 10_000L,
                inAnalysis = halfIn,
                inPositionMs = 0L,
            )
        assertEquals(1f, halfSpeed, 0.005f)

        // Tracks >6% apart remain untouched.
        val farIn = out.copy(songId = "far", bpm = 140f)
        assertEquals(
            1f,
            CrossfadeMath.beatSpeedWithAnalysis(null, null, out, 10_000L, farIn, 0L),
            0f,
        )
    }

    private fun analysis(
        fadeOutMs: Long = 0L,
        quietIntroMs: Long = 0L,
        firstSoundMs: Long = 0L,
        outroStartMs: Long? = null,
        bpm: Float? = null,
        bpmConfidence: Float = 0f,
    ) =
        TrackAnalysis(
            songId = "song",
            durationMs = 180_000L,
            firstSoundMs = firstSoundMs,
            lastSoundMs = 180_000L,
            outroStartMs = outroStartMs,
            fadeOutMs = fadeOutMs,
            quietIntroMs = quietIntroMs,
            bpm = bpm,
            bpmConfidence = bpmConfidence,
            firstBeatOffsetMs = 0L,
        )

    @Test
    fun explicitTransitionStylesAreHonored() {
        val hardOut = analysis()
        val hardIn = analysis()
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.BLEND, hardOut, hardIn),
        )
        assertEquals(
            TransitionStyle.CUT,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.CUT,
                analysis(fadeOutMs = 8_000L),
                analysis(quietIntroMs = 6_000L),
            ),
        )
    }

    @Test
    fun autoTransitionStyleFallsBackToBlendWhenUnanalyzed() {
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.AUTO, null, null),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.AUTO, analysis(), null),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.AUTO, null, analysis()),
        )
    }

    @Test
    fun autoTransitionStyleCutsHardEdgesAndBlendsSoftEdges() {
        // Both tracks end/start at full level: a blend would smear two hard edges.
        assertEquals(
            TransitionStyle.CUT,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.AUTO, analysis(), analysis()),
        )
        // A fading outro or a quiet intro blends.
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                analysis(fadeOutMs = 6_000L),
                analysis(),
            ),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                analysis(),
                analysis(quietIntroMs = 4_000L),
            ),
        )
        // A long outro tail blends even without a measured fade-out.
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                analysis(outroStartMs = 170_000L),
                analysis(),
            ),
        )
    }

    @Test
    fun autoTransitionStyleUsesBpmConfidenceAndCloseness() {
        val softOut = analysis(fadeOutMs = 6_000L, bpm = 100f, bpmConfidence = 0.9f)
        // Confident, far-apart tempos with a hard incoming start: cut.
        assertEquals(
            TransitionStyle.CUT,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                softOut,
                analysis(bpm = 130f, bpmConfidence = 0.9f),
            ),
        )
        // Close tempos blend; half-time folds to the same tempo and blends.
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                softOut,
                analysis(bpm = 103f, bpmConfidence = 0.9f),
            ),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                softOut.copy(bpm = 120f),
                analysis(bpm = 60f, bpmConfidence = 0.9f),
            ),
        )
        // Low-confidence BPM never forces a cut.
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.resolveTransitionStyle(TransitionMode.AUTOMIX,
                TransitionStyle.AUTO,
                softOut,
                analysis(bpm = 130f, bpmConfidence = 0.1f),
            ),
        )
    }

    @Test
    fun savedTransitionStyleDoesNotLeakIntoNonAutomixModes() {
        // Hard edges would cut under Automix + Auto, and Cut is explicit: neither may leak
        // into Standard/Smart/Adaptive, which always blend.
        for (mode in
            listOf(TransitionMode.STANDARD, TransitionMode.SMART, TransitionMode.ADAPTIVE)) {
            for (style in TransitionStyle.entries) {
                assertEquals(
                    TransitionStyle.BLEND,
                    CrossfadeMath.resolveTransitionStyle(mode, style, analysis(), analysis()),
                )
                assertEquals(
                    TransitionStyle.BLEND,
                    CrossfadeMath.manualTransitionStyle(mode, style),
                )
            }
        }
        // Under Automix a manual skip cuts only for an explicit Cut.
        assertEquals(
            TransitionStyle.CUT,
            CrossfadeMath.manualTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.CUT),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.manualTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.AUTO),
        )
        assertEquals(
            TransitionStyle.BLEND,
            CrossfadeMath.manualTransitionStyle(TransitionMode.AUTOMIX, TransitionStyle.BLEND),
        )
    }

    @Test
    fun beatMatchingFollowsTransitionMode() {
        val out = analysis(bpm = 120f, bpmConfidence = 0.9f)
        val incoming = analysis(bpm = 116f, bpmConfidence = 0.9f)
        assertFalse(CrossfadeMath.beatMatchingEnabled(TransitionMode.STANDARD))
        for (mode in
            listOf(TransitionMode.SMART, TransitionMode.ADAPTIVE, TransitionMode.AUTOMIX)) {
            assertTrue(CrossfadeMath.beatMatchingEnabled(mode))
            val target =
                CrossfadeMath.beatMatchingTarget(mode, null, null, out, 10_000L, incoming, 0L)
            assertTrue(target in 1.02f..1.06f)
        }
        // Standard never nudges off the base speed, from analysis or live beats.
        assertEquals(
            1f,
            CrossfadeMath.beatMatchingTarget(
                TransitionMode.STANDARD,
                null,
                null,
                out,
                10_000L,
                incoming,
                0L,
            ),
            0f,
        )
        assertEquals(
            1f,
            CrossfadeMath.beatMatchingTarget(
                TransitionMode.STANDARD,
                Beat(500, 100),
                Beat(500, 0),
                out,
                10_000L,
                incoming,
                0L,
            ),
            0f,
        )
        // Low-confidence analysis stays gated in beat-matching modes.
        assertEquals(
            1f,
            CrossfadeMath.beatMatchingTarget(
                TransitionMode.AUTOMIX,
                null,
                null,
                out.copy(bpmConfidence = 0.1f),
                10_000L,
                incoming.copy(bpmConfidence = 0.1f),
                0L,
            ),
            0f,
        )
    }

    @Test
    fun settleCorrectionReturnsSmoothlyToBaseSpeed() {
        assertEquals(1f, CrossfadeMath.settleCorrection(1f, 150), 0f)
        assertEquals(1.05f, CrossfadeMath.settleCorrection(1.06f, 150), 0.0001f)
        assertEquals(0.95f, CrossfadeMath.settleCorrection(0.94f, 150), 0.0001f)
        // Never overshoots the base speed, from either side.
        assertEquals(1f, CrossfadeMath.settleCorrection(1.005f, 150), 0f)
        assertEquals(1f, CrossfadeMath.settleCorrection(0.995f, 150), 0f)
        var correction = 1.06f
        repeat(6) { correction = CrossfadeMath.settleCorrection(correction, 150) }
        assertEquals(1f, correction, 0.0001f)
    }
}
