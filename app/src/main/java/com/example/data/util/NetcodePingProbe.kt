package com.example.data.util

import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RelayProbeSample(
    val hostLabel: String,
    val rttMs: Int,
    val success: Boolean
)

data class NetcodePingReport(
    val samples: List<RelayProbeSample>,
    val avgPingMs: Int,
    val minPingMs: Int,
    val maxPingMs: Int,
    val jitterMs: Int,
    val packetSuccessPct: Int,
    val recommendedRollbackFrames: Int,
    val qualityLabel: String
)

object NetcodePingProbe {

    private val relayEndpoints = listOf(
        "Servidor Principal (1.1.1.1)" to ("1.1.1.1" to 443),
        "Servidor Google (8.8.8.8)" to ("8.8.8.8" to 443),
        "Servidor Quad9 (9.9.9.9)" to ("9.9.9.9" to 443),
        "Servidor Secundário (1.0.0.1)" to ("1.0.0.1" to 443)
    )

    suspend fun runDiagnostics(roundsPerRelay: Int = 2): NetcodePingReport =
        withContext(Dispatchers.IO) {
            val allSamples = mutableListOf<RelayProbeSample>()

            repeat(roundsPerRelay) {
                for ((label, endpoint) in relayEndpoints) {
                    val (host, port) = endpoint
                    val rtt = measureTcpConnectMs(host, port, timeoutMs = 1500)
                    allSamples.add(
                        RelayProbeSample(
                            hostLabel = label,
                            rttMs = rtt ?: 0,
                            success = rtt != null
                        )
                    )
                }
            }

            val validRtts = allSamples.filter { it.success }.map { it.rttMs }
            val successPct = if (allSamples.isEmpty()) 0 else (validRtts.size * 100) / allSamples.size

            if (validRtts.isEmpty()) {
                return@withContext NetcodePingReport(
                    samples = allSamples,
                    avgPingMs = 0,
                    minPingMs = 0,
                    maxPingMs = 0,
                    jitterMs = 0,
                    packetSuccessPct = 0,
                    recommendedRollbackFrames = 4,
                    qualityLabel = "Sem resposta de rede"
                )
            }

            val avg = validRtts.average()
            val min = validRtts.min()
            val max = validRtts.max()
            val variance = validRtts.map { (it - avg).pow(2) }.average()
            val jitter = sqrt(variance).roundToInt()
            val avgInt = avg.roundToInt()

            val recommendedFrames = when {
                avgInt <= 35 && jitter <= 6 -> 1
                avgInt <= 65 && jitter <= 12 -> 2
                avgInt <= 110 && jitter <= 20 -> 3
                avgInt <= 160 -> 4
                else -> 5
            }

            val quality = when {
                avgInt <= 40 && jitter <= 8 -> "Excelente (Torneio)"
                avgInt <= 85 && jitter <= 15 -> "Ótima (Partida Fluida)"
                avgInt <= 135 -> "Jogável (Ajuste o Atraso)"
                else -> "Latência Alta"
            }

            NetcodePingReport(
                samples = allSamples,
                avgPingMs = avgInt,
                minPingMs = min,
                maxPingMs = max,
                jitterMs = jitter,
                packetSuccessPct = successPct,
                recommendedRollbackFrames = recommendedFrames,
                qualityLabel = quality
            )
        }

    private fun measureTcpConnectMs(host: String, port: Int, timeoutMs: Int): Int? {
        return try {
            Socket().use { socket ->
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).roundToInt()
                elapsedMs.coerceAtLeast(1)
            }
        } catch (_: Exception) {
            null
        }
    }
}
