package com.example.ui.arena

import com.example.data.model.ArcadeCommand
import kotlin.math.abs

enum class AiTrainingMode(val labelPt: String, val shortLabelPt: String) {
    ADAPTIVE_NIGHTMARE("IA Adaptativa Extrema", "IA Extrema"),
    REACTIVE_GUARD("Defesa Reativa", "Defesa"),
    PASSIVE_DUMMY("Saco de Pancada", "Passivo")
}

enum class FighterAction(val labelPt: String) {
    IDLE("Neutro"),
    WALK_FWD("Avançando"),
    WALK_BACK("Recuando"),
    CROUCH("Agachado"),
    JUMP("No Ar"),
    ROLL_EVADE("Esquiva / Rolamento"),
    ATTACK_LIGHT("Golpe Rápido"),
    ATTACK_HEAVY("Golpe Forte"),
    SPECIAL_FIREBALL("Magia"),
    SPECIAL_DP("Anti-Aéreo (DP)"),
    SPECIAL_RUSH("Avanço Especial"),
    SUPER_MAX("SUPER MAX"),
    BLOCKING("Bloqueio"),
    PARRY("Parry Perfeito"),
    HITSTUN("Acertado"),
    KNOCKDOWN("Derrubado")
}

enum class GuardStance {
    HIGH,
    LOW
}

data class FighterState(
    val x: Float,
    val y: Float = GROUND_Y,
    val velX: Float = 0f,
    val velY: Float = 0f,
    val hp: Int = MAX_HP,
    val maxHp: Int = MAX_HP,
    val powerGauge: Int = 100, // 0..300 (each 100 = 1 bar)
    val action: FighterAction = FighterAction.IDLE,
    val actionFramesLeft: Int = 0,
    val invincibleFrames: Int = 0,
    val hitFlashFrames: Int = 0,
    val activeHitConsumed: Boolean = false,
    val facingRight: Boolean = true,
    val guardStance: GuardStance = GuardStance.HIGH,
    val comboCounter: Int = 0
) {
    val isAirborne: Boolean get() = y < GROUND_Y - 0.01f
    val isInvincible: Boolean get() = invincibleFrames > 0
    val isBusy: Boolean get() = actionFramesLeft > 0 && action !in setOf(
        FighterAction.IDLE,
        FighterAction.WALK_FWD,
        FighterAction.WALK_BACK,
        FighterAction.CROUCH
    )

    companion object {
        const val GROUND_Y = 0.78f
        const val MAX_HP = 1000
        const val MAX_POWER = 300
    }
}

data class ArenaProjectile(
    val id: Long,
    val fromPlayer: Boolean,
    val x: Float,
    val y: Float,
    val velX: Float,
    val damage: Int,
    val isSuper: Boolean = false
)

data class PlayerHabitProfile(
    val jumpInAttempts: Int = 0,
    val projectileAttempts: Int = 0,
    val closePressureAttempts: Int = 0,
    val lowAttackAttempts: Int = 0,
    val highAttackAttempts: Int = 0,
    val repeatedPatternStreak: Int = 0,
    val lastCommandCode: String = "",
    val totalPlayerAttacks: Int = 0,
    val totalAiCounters: Int = 0,
    val adaptationScore: Float = 0.68f, // 0.0f..1.0f (starts tough at 68% in Extreme mode)
    val impossibleLock: Boolean = false
) {
    val effectiveAdaptation: Float
        get() = if (impossibleLock) 1.0f else adaptationScore.coerceIn(0f, 1f)

    val antiAirReadiness: Int
        get() = ((0.45f + effectiveAdaptation * 0.55f + (jumpInAttempts * 0.06f)) * 100f)
            .toInt().coerceIn(0, 100)

    val antiFireballReadiness: Int
        get() = ((0.40f + effectiveAdaptation * 0.60f + (projectileAttempts * 0.07f)) * 100f)
            .toInt().coerceIn(0, 100)

    val parryReadiness: Int
        get() = ((0.35f + effectiveAdaptation * 0.65f + (repeatedPatternStreak * 0.12f)) * 100f)
            .toInt().coerceIn(0, 100)
}

data class ArenaMatchState(
    val mode: AiTrainingMode = AiTrainingMode.ADAPTIVE_NIGHTMARE,
    val player: FighterState = FighterState(x = 0.25f, facingRight = true),
    val ai: FighterState = FighterState(x = 0.75f, facingRight = false, powerGauge = 150),
    val projectiles: List<ArenaProjectile> = emptyList(),
    val habits: PlayerHabitProfile = PlayerHabitProfile(),
    val aiReadoutBanner: String = "IA Adaptativa pronta • Lendo seu estilo de luta",
    val playerBanner: String = "Pronto • Teste ↓↘→, →↓↘ ou ataques",
    val playerRoundsWon: Int = 0,
    val aiRoundsWon: Int = 0,
    val roundResetTimer: Int = 0,
    val tickCount: Long = 0L,
    val nextProjectileId: Long = 1L,
    val aiDecisionCooldown: Int = 0
)

object AdaptiveAiEngine {

    fun createInitialState(
        mode: AiTrainingMode = AiTrainingMode.ADAPTIVE_NIGHTMARE,
        impossibleLock: Boolean = false
    ): ArenaMatchState {
        return ArenaMatchState(
            mode = mode,
            habits = PlayerHabitProfile(
                adaptationScore = if (impossibleLock) 1.0f else 0.68f,
                impossibleLock = impossibleLock
            ),
            aiReadoutBanner = when {
                impossibleLock -> "MODO IMPOSSÍVEL (100%) ATIVO • Leitura instantânea de inputs!"
                mode == AiTrainingMode.ADAPTIVE_NIGHTMARE -> "IA Adaptativa Extrema • Analisando seus padrões..."
                mode == AiTrainingMode.REACTIVE_GUARD -> "Defesa Reativa • Pratique pressão e quebra de guarda"
                else -> "Modo Passivo • Pratique seus combos livremente"
            }
        )
    }

    fun setTrainingMode(state: ArenaMatchState, mode: AiTrainingMode): ArenaMatchState {
        val banner = when (mode) {
            AiTrainingMode.ADAPTIVE_NIGHTMARE ->
                if (state.habits.impossibleLock) "MODO IMPOSSÍVEL (100%) ATIVO • Sem piedade!"
                else "IA Adaptativa Extrema ativada (${(state.habits.effectiveAdaptation * 100).toInt()}%)"
            AiTrainingMode.REACTIVE_GUARD -> "Defesa Reativa ativada • IA defende e responde no intervalo"
            AiTrainingMode.PASSIVE_DUMMY -> "Saco de Pancada ativado • Treino livre de combos"
        }
        return state.copy(mode = mode, aiReadoutBanner = banner)
    }

    fun toggleImpossibleLock(state: ArenaMatchState, locked: Boolean): ArenaMatchState {
        val updatedHabits = state.habits.copy(
            impossibleLock = locked,
            adaptationScore = if (locked) 1.0f else state.habits.adaptationScore.coerceAtLeast(0.68f)
        )
        return state.copy(
            mode = if (locked) AiTrainingMode.ADAPTIVE_NIGHTMARE else state.mode,
            habits = updatedHabits,
            aiReadoutBanner = if (locked) {
                "MODO IMPOSSÍVEL (100%): IA lê frames de ataque, dá Parry e pune tudo!"
            } else {
                "Adaptação dinâmica restaurada (${(updatedHabits.adaptationScore * 100).toInt()}%)"
            }
        )
    }

    fun resetMemory(state: ArenaMatchState): ArenaMatchState {
        return createInitialState(mode = state.mode, impossibleLock = false)
    }

    fun applyPlayerInput(
        state: ArenaMatchState,
        command: ArcadeCommand,
        currentDirectionNumpad: Int,
        recentDirections: List<Int>
    ): ArenaMatchState {
        if (state.roundResetTimer > 0) return state
        val p = state.player
        if (p.action == FighterAction.HITSTUN || p.action == FighterAction.KNOCKDOWN) return state

        val seq = recentDirections.takeLast(6).joinToString("")
        val seqShort = seq.takeLast(4)
        val facingSign = if (p.facingRight) 1f else -1f

        // Detect motion inputs (support double-QCF for Super MAX, DP 623, QCF 236, QCB 214)
        val isSuperMotion = seq.contains("236236") || seq.contains("23626") || seq.contains("2626")
        val isDpMotion = seqShort.contains("623") || seqShort.contains("421")
        val isQcfMotion = seqShort.contains("236") || seqShort.contains("26")
        val isQcbMotion = seqShort.contains("214") || seqShort.contains("24")

        val isAttack = !command.isDirectional &&
            command != ArcadeCommand.COIN &&
            command != ArcadeCommand.START

        if (!isAttack) {
            return state
        }

        // Prevent cancelling recovery mid-swing unless cancelling normal into special/super
        val canCancelNormal = p.action in setOf(FighterAction.ATTACK_LIGHT, FighterAction.ATTACK_HEAVY) &&
            (isSuperMotion || isDpMotion || isQcfMotion || isQcbMotion || command == ArcadeCommand.MK)
        if (p.isBusy && !canCancelNormal) {
            return state
        }

        var nextPlayerBanner = state.playerBanner
        var newProjectiles = state.projectiles
        var nextProjId = state.nextProjectileId
        var nextAction = FighterAction.ATTACK_LIGHT
        var frames = 16
        var invFrames = 0
        var nextVelX = 0f
        var nextVelY = p.velY
        var powerGain = 14
        var powerSpend = 0
        var attackTag = command.code

        val dist = abs(state.ai.x - p.x)
        val isLow = currentDirectionNumpad in listOf(1, 2, 3)

        when {
            (isSuperMotion || (isQcfMotion && (command == ArcadeCommand.HP || command == ArcadeCommand.HK))) &&
                p.powerGauge >= 100 -> {
                nextAction = FighterAction.SUPER_MAX
                frames = 34
                invFrames = 14
                powerSpend = 100
                powerGain = 0
                nextPlayerBanner = "SUPER MAX (SDM) DISPARADO!"
                newProjectiles = newProjectiles + ArenaProjectile(
                    id = nextProjId++,
                    fromPlayer = true,
                    x = (p.x + facingSign * 0.07f).coerceIn(0.05f, 0.95f),
                    y = p.y - 0.08f,
                    velX = facingSign * 0.032f,
                    damage = 220,
                    isSuper = true
                )
                attackTag = "SUPER_MAX"
            }
            command == ArcadeCommand.MK || (isQcbMotion && command == ArcadeCommand.LK) -> {
                nextAction = FighterAction.ROLL_EVADE
                frames = 20
                invFrames = 14
                nextVelX = facingSign * 0.022f
                nextPlayerBanner = "Rolamento / Esquiva (Invencível)"
                attackTag = "ROLL"
            }
            isDpMotion -> {
                nextAction = FighterAction.SPECIAL_DP
                frames = 26
                invFrames = 10
                nextVelY = -0.052f
                nextVelX = facingSign * 0.006f
                nextPlayerBanner = "SHORYUKEN / ANTI-AÉREO (→↓↘ + ${command.shortLabel})!"
                attackTag = "DP"
            }
            isQcfMotion -> {
                nextAction = FighterAction.SPECIAL_FIREBALL
                frames = 22
                nextPlayerBanner = "MAGIA / PROJÉTIL (↓↘→ + ${command.shortLabel})!"
                newProjectiles = newProjectiles + ArenaProjectile(
                    id = nextProjId++,
                    fromPlayer = true,
                    x = (p.x + facingSign * 0.08f).coerceIn(0.05f, 0.95f),
                    y = p.y - 0.08f,
                    velX = facingSign * 0.025f,
                    damage = 95,
                    isSuper = false
                )
                attackTag = "FIREBALL"
            }
            isQcbMotion -> {
                nextAction = FighterAction.SPECIAL_RUSH
                frames = 24
                nextVelX = facingSign * 0.020f
                nextPlayerBanner = "INVESTIDA ESPECIAL (↓↙← + ${command.shortLabel})!"
                attackTag = "RUSH"
            }
            command == ArcadeCommand.HP || command == ArcadeCommand.HK -> {
                nextAction = FighterAction.ATTACK_HEAVY
                frames = 20
                nextPlayerBanner = "Golpe Forte [${command.shortLabel}]"
                attackTag = "HEAVY_${command.code}"
            }
            command == ArcadeCommand.MP -> {
                nextAction = FighterAction.ATTACK_HEAVY
                frames = 16
                nextPlayerBanner = "Golpe Médio [${command.shortLabel}]"
                attackTag = "MED_${command.code}"
            }
            else -> {
                nextAction = FighterAction.ATTACK_LIGHT
                frames = 12
                nextPlayerBanner = "Golpe Rápido [${command.shortLabel}]"
                attackTag = "LIGHT_${command.code}"
            }
        }

        // Profile the player's habit immediately (input reading / adaptation!)
        val prevHabits = state.habits
        val isRepeated = prevHabits.lastCommandCode == attackTag
        val newStreak = if (isRepeated) (prevHabits.repeatedPatternStreak + 1).coerceAtMost(12) else 0
        val newAdapt = (prevHabits.adaptationScore + 0.028f + (if (isRepeated) 0.03f else 0f))
            .coerceAtMost(1.0f)

        val updatedHabits = prevHabits.copy(
            jumpInAttempts = prevHabits.jumpInAttempts + if (p.isAirborne) 1 else 0,
            projectileAttempts = prevHabits.projectileAttempts +
                if (nextAction == FighterAction.SPECIAL_FIREBALL || nextAction == FighterAction.SUPER_MAX) 1 else 0,
            closePressureAttempts = prevHabits.closePressureAttempts + if (dist < 0.24f) 1 else 0,
            lowAttackAttempts = prevHabits.lowAttackAttempts + if (isLow) 1 else 0,
            highAttackAttempts = prevHabits.highAttackAttempts + if (!isLow) 1 else 0,
            repeatedPatternStreak = newStreak,
            lastCommandCode = attackTag,
            totalPlayerAttacks = prevHabits.totalPlayerAttacks + 1,
            adaptationScore = if (prevHabits.impossibleLock) 1.0f else newAdapt
        )

        val updatedPlayer = p.copy(
            action = nextAction,
            actionFramesLeft = frames,
            invincibleFrames = invFrames,
            velX = nextVelX,
            velY = nextVelY,
            activeHitConsumed = false,
            guardStance = if (isLow) GuardStance.LOW else GuardStance.HIGH,
            powerGauge = (p.powerGauge - powerSpend + powerGain).coerceIn(0, FighterState.MAX_POWER)
        )

        val intermediate = state.copy(
            player = updatedPlayer,
            projectiles = newProjectiles,
            habits = updatedHabits,
            playerBanner = nextPlayerBanner,
            nextProjectileId = nextProjId
        )

        // Adaptive AI reacts immediately on startup frames in Adaptive Nightmare mode!
        return triggerAdaptiveReactionOnPlayerStartup(intermediate, isLow)
    }

    fun stepFrame(
        state: ArenaMatchState,
        playerDirectionNumpad: Int
    ): ArenaMatchState {
        // Handle post-KO brief pause & round reset (keeping AI memory!)
        if (state.roundResetTimer > 0) {
            val nextTimer = state.roundResetTimer - 1
            return if (nextTimer == 0) {
                state.copy(
                    player = FighterState(
                        x = 0.25f,
                        facingRight = true,
                        powerGauge = state.player.powerGauge.coerceAtLeast(100)
                    ),
                    ai = FighterState(
                        x = 0.75f,
                        facingRight = false,
                        powerGauge = (state.ai.powerGauge + 100).coerceAtMost(FighterState.MAX_POWER)
                    ),
                    projectiles = emptyList(),
                    roundResetTimer = 0,
                    aiReadoutBanner = "Novo Round • IA manteve ${(state.habits.effectiveAdaptation * 100).toInt()}% de leitura sobre você!",
                    playerBanner = "Round reiniciado • Adapte sua estratégia!"
                )
            } else {
                state.copy(roundResetTimer = nextTimer)
            }
        }

        var player = state.player
        var ai = state.ai
        var habits = state.habits
        var aiBanner = state.aiReadoutBanner
        var playerBanner = state.playerBanner
        var projectiles = state.projectiles
        var nextProjId = state.nextProjectileId
        var aiCooldown = (state.aiDecisionCooldown - 1).coerceAtLeast(0)

        // Face each other when idle/walking
        if (!player.isBusy) {
            player = player.copy(facingRight = ai.x >= player.x)
        }
        if (!ai.isBusy) {
            ai = ai.copy(facingRight = player.x >= ai.x)
        }

        // Player movement from stick
        if (!player.isBusy && player.action != FighterAction.HITSTUN && player.action != FighterAction.KNOCKDOWN) {
            var moveVelX = 0f
            var nextAction = FighterAction.IDLE
            var jumpVelY = player.velY
            when (playerDirectionNumpad) {
                6, 9, 3 -> {
                    moveVelX = 0.0085f
                    if (!player.isAirborne) nextAction = if (player.facingRight) FighterAction.WALK_FWD else FighterAction.WALK_BACK
                }
                4, 7, 1 -> {
                    moveVelX = -0.0085f
                    if (!player.isAirborne) nextAction = if (player.facingRight) FighterAction.WALK_BACK else FighterAction.WALK_FWD
                }
                2 -> {
                    if (!player.isAirborne) nextAction = FighterAction.CROUCH
                }
            }
            if (playerDirectionNumpad in listOf(7, 8, 9) && !player.isAirborne) {
                jumpVelY = -0.050f
                nextAction = FighterAction.JUMP
            }
            player = player.copy(
                velX = moveVelX,
                velY = jumpVelY,
                action = if (player.isAirborne) FighterAction.JUMP else nextAction,
                guardStance = if (playerDirectionNumpad in listOf(1, 2, 3)) GuardStance.LOW else GuardStance.HIGH
            )
        }

        // AI continuous frame-by-frame decision engine
        val dist = abs(ai.x - player.x)
        if (state.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE && !ai.isBusy && aiCooldown == 0) {
            val decision = decideAdaptiveAiAction(ai, player, projectiles, habits, dist)
            if (decision != null) {
                ai = decision.updatedAi
                if (decision.spawnedProjectile != null) {
                    projectiles = projectiles + decision.spawnedProjectile.copy(id = nextProjId++)
                }
                if (decision.banner != null) {
                    aiBanner = decision.banner
                }
                if (decision.countedAsCounter) {
                    habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1)
                }
                aiCooldown = decision.cooldownFrames
            }
        } else if (state.mode == AiTrainingMode.REACTIVE_GUARD && !ai.isBusy) {
            val playerAttacking = player.action in ATTACKING_ACTIONS ||
                projectiles.any { it.fromPlayer && abs(it.x - ai.x) < 0.26f }
            if (playerAttacking && dist < 0.30f) {
                ai = ai.copy(
                    action = FighterAction.BLOCKING,
                    actionFramesLeft = 14,
                    guardStance = if (player.guardStance == GuardStance.LOW) GuardStance.LOW else GuardStance.HIGH
                )
            } else if (dist > 0.25f) {
                val sign = if (ai.facingRight) 1f else -1f
                ai = ai.copy(action = FighterAction.WALK_FWD, velX = sign * 0.0055f)
            } else {
                ai = ai.copy(action = FighterAction.IDLE, velX = 0f)
            }
        } else if (state.mode == AiTrainingMode.PASSIVE_DUMMY && !ai.isBusy) {
            ai = ai.copy(action = FighterAction.IDLE, velX = 0f)
        }

        // Physics update for Player and AI
        player = advancePhysics(player)
        ai = advancePhysics(ai)

        // Prevent fighter overlap on ground
        val newDist = abs(ai.x - player.x)
        if (newDist < 0.09f && !player.isAirborne && !ai.isAirborne &&
            player.action != FighterAction.ROLL_EVADE && ai.action != FighterAction.ROLL_EVADE
        ) {
            val mid = (player.x + ai.x) / 2f
            if (player.x <= ai.x) {
                player = player.copy(x = (mid - 0.046f).coerceIn(0.08f, 0.86f))
                ai = ai.copy(x = (mid + 0.046f).coerceIn(0.14f, 0.92f))
            } else {
                ai = ai.copy(x = (mid - 0.046f).coerceIn(0.08f, 0.86f))
                player = player.copy(x = (mid + 0.046f).coerceIn(0.14f, 0.92f))
            }
        }

        // Advance and collide projectiles
        val survivingProjectiles = mutableListOf<ArenaProjectile>()
        val movedProjectiles = projectiles.map { it.copy(x = it.x + it.velX) }
            .filter { it.x in 0.03f..0.97f }

        val cancelledIds = mutableSetOf<Long>()
        for (i in movedProjectiles.indices) {
            val p1 = movedProjectiles[i]
            if (p1.id in cancelledIds) continue
            for (j in i + 1 until movedProjectiles.size) {
                val p2 = movedProjectiles[j]
                if (p2.id in cancelledIds || p1.fromPlayer == p2.fromPlayer) continue
                if (abs(p1.x - p2.x) < 0.05f) {
                    if (p1.isSuper && !p2.isSuper) {
                        cancelledIds += p2.id
                    } else if (p2.isSuper && !p1.isSuper) {
                        cancelledIds += p1.id
                    } else {
                        cancelledIds += p1.id
                        cancelledIds += p2.id
                    }
                }
            }
        }

        for (proj in movedProjectiles) {
            if (proj.id in cancelledIds) continue
            if (proj.fromPlayer) {
                val hitAi = abs(proj.x - ai.x) < 0.065f && abs(proj.y - (ai.y - 0.08f)) < 0.14f
                if (hitAi) {
                    if (ai.isInvincible || ai.action == FighterAction.PARRY) {
                        if (ai.action == FighterAction.PARRY) {
                            aiBanner = "PARRY EM MAGIA! IA absorveu energia (+50 Barra)"
                            ai = ai.copy(powerGauge = (ai.powerGauge + 50).coerceAtMost(FighterState.MAX_POWER))
                        }
                    } else if (isFighterBlocking(ai, isLowAttack = false)) {
                        val chip = (proj.damage * 0.12f).toInt()
                        ai = ai.copy(
                            hp = (ai.hp - chip).coerceAtLeast(1),
                            hitFlashFrames = 5
                        )
                    } else {
                        ai = applyHitToFighter(ai, proj.damage, launch = proj.isSuper, pushDir = if (proj.velX >= 0) 0.03f else -0.03f)
                        player = player.copy(
                            comboCounter = player.comboCounter + 1,
                            powerGauge = (player.powerGauge + 25).coerceAtMost(FighterState.MAX_POWER)
                        )
                    }
                } else {
                    survivingProjectiles += proj
                }
            } else {
                val hitPlayer = abs(proj.x - player.x) < 0.065f && abs(proj.y - (player.y - 0.08f)) < 0.14f
                if (hitPlayer) {
                    if (player.isInvincible) {
                        playerBanner = "Esquiva perfeita através do projétil!"
                    } else if (isPlayerHoldingBack(player, playerDirectionNumpad)) {
                        val chip = (proj.damage * 0.12f).toInt()
                        player = player.copy(
                            hp = (player.hp - chip).coerceAtLeast(1),
                            action = FighterAction.BLOCKING,
                            actionFramesLeft = 12,
                            hitFlashFrames = 4
                        )
                        playerBanner = "Bloqueou projétil (Segurando para trás)"
                    } else {
                        player = applyHitToFighter(player, proj.damage, launch = proj.isSuper, pushDir = if (proj.velX >= 0) 0.035f else -0.035f)
                        ai = ai.copy(
                            comboCounter = ai.comboCounter + 1,
                            powerGauge = (ai.powerGauge + 30).coerceAtMost(FighterState.MAX_POWER)
                        )
                        playerBanner = if (proj.isSuper) "ACERTADO POR SUPER MAX DA IA!" else "Acertado por magia da IA!"
                    }
                } else {
                    survivingProjectiles += proj
                }
            }
        }

        // Melee collision: Player -> AI
        val currentDist = abs(ai.x - player.x)
        if (!player.activeHitConsumed && player.action in MELEE_ATTACK_ACTIONS && currentDist < attackReach(player.action)) {
            player = player.copy(activeHitConsumed = true)
            if (ai.isInvincible) {
                aiBanner = "Golpe atravessou invencibilidade da IA!"
            } else if (ai.action == FighterAction.PARRY) {
                aiBanner = "PARRY PERFEITO! IA anulou seu ${player.action.labelPt}!"
                ai = ai.copy(
                    powerGauge = (ai.powerGauge + 45).coerceAtMost(FighterState.MAX_POWER),
                    actionFramesLeft = 2
                )
                habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1)
            } else if (state.mode != AiTrainingMode.PASSIVE_DUMMY && isAiGuarding(ai, player, habits)) {
                ai = ai.copy(
                    action = FighterAction.BLOCKING,
                    actionFramesLeft = 12,
                    hitFlashFrames = 4,
                    hp = (ai.hp - 8).coerceAtLeast(1)
                )
                if (state.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE) {
                    aiBanner = "IA bloqueou seu padrão e preparou contra-ataque!"
                }
            } else {
                val dmg = meleeDamage(player.action)
                val launch = player.action == FighterAction.SPECIAL_DP || player.action == FighterAction.SPECIAL_RUSH
                val push = if (player.facingRight) 0.035f else -0.035f
                ai = applyHitToFighter(ai, dmg, launch = launch, pushDir = push)
                player = player.copy(
                    comboCounter = player.comboCounter + 1,
                    powerGauge = (player.powerGauge + 22).coerceAtMost(FighterState.MAX_POWER)
                )
                // Getting hit makes the adaptive AI immediately learn faster!
                if (state.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE) {
                    val boosted = (habits.adaptationScore + 0.045f).coerceAtMost(1.0f)
                    habits = habits.copy(adaptationScore = if (habits.impossibleLock) 1.0f else boosted)
                }
            }
        }

        // Melee collision: AI -> Player
        if (!ai.activeHitConsumed && ai.action in MELEE_ATTACK_ACTIONS && currentDist < attackReach(ai.action)) {
            ai = ai.copy(activeHitConsumed = true)
            if (player.isInvincible) {
                playerBanner = "Você desviou do ataque da IA!"
            } else if (isPlayerHoldingBack(player, playerDirectionNumpad) && ai.action != FighterAction.SUPER_MAX) {
                player = player.copy(
                    action = FighterAction.BLOCKING,
                    actionFramesLeft = 10,
                    hitFlashFrames = 4,
                    hp = (player.hp - 10).coerceAtLeast(1)
                )
                playerBanner = "Defesa perfeita!"
            } else {
                val dmg = meleeDamage(ai.action)
                val launch = ai.action in setOf(FighterAction.SPECIAL_DP, FighterAction.SPECIAL_RUSH, FighterAction.SUPER_MAX)
                val push = if (ai.facingRight) 0.042f else -0.042f
                player = applyHitToFighter(player, dmg, launch = launch, pushDir = push)
                ai = ai.copy(
                    comboCounter = ai.comboCounter + 1,
                    powerGauge = (ai.powerGauge + 26).coerceAtMost(FighterState.MAX_POWER)
                )
                playerBanner = "Punido por ${ai.action.labelPt} da IA!"
            }
        }

        // Check KO / Round finish
        var roundReset = 0
        var pWins = state.playerRoundsWon
        var aWins = state.aiRoundsWon
        if (player.hp <= 0) {
            aWins += 1
            roundReset = 75
            ai = ai.copy(hp = FighterState.MAX_HP) // Boss heals on KO banner before next round
            player = player.copy(action = FighterAction.KNOCKDOWN, actionFramesLeft = 60)
            aiBanner = "K.O.! IA Adaptativa venceu ($aWins x $pWins) • Dificuldade mantida!"
        } else if (ai.hp <= 0) {
            pWins += 1
            roundReset = 75
            ai = ai.copy(action = FighterAction.KNOCKDOWN, actionFramesLeft = 60)
            val boosted = (habits.adaptationScore + 0.12f).coerceAtMost(1.0f)
            habits = habits.copy(adaptationScore = if (habits.impossibleLock) 1.0f else boosted)
            aiBanner = "Você derrubou a IA! Adaptação subiu para ${(habits.effectiveAdaptation * 100).toInt()}%!"
        }

        return state.copy(
            player = player,
            ai = ai,
            projectiles = survivingProjectiles,
            habits = habits,
            aiReadoutBanner = aiBanner,
            playerBanner = playerBanner,
            playerRoundsWon = pWins,
            aiRoundsWon = aWins,
            roundResetTimer = roundReset,
            tickCount = state.tickCount + 1L,
            nextProjectileId = nextProjId,
            aiDecisionCooldown = aiCooldown
        )
    }

    private fun triggerAdaptiveReactionOnPlayerStartup(
        state: ArenaMatchState,
        playerIsLow: Boolean
    ): ArenaMatchState {
        if (state.mode != AiTrainingMode.ADAPTIVE_NIGHTMARE) return state
        val ai = state.ai
        if (ai.isBusy || ai.action == FighterAction.HITSTUN || ai.action == FighterAction.KNOCKDOWN) {
            return state
        }

        val player = state.player
        val habits = state.habits
        val adapt = habits.effectiveAdaptation
        val dist = abs(ai.x - player.x)
        val facingSign = if (ai.facingRight) 1f else -1f

        // 1. Player jumped in or is airborne near AI -> Instant Anti-Air DP!
        if ((player.isAirborne || player.action == FighterAction.SPECIAL_DP) &&
            dist < 0.34f &&
            (habits.impossibleLock || habits.jumpInAttempts >= 1 || adapt >= 0.72f)
        ) {
            val reactedAi = ai.copy(
                action = FighterAction.SPECIAL_DP,
                actionFramesLeft = 24,
                invincibleFrames = 14,
                velY = -0.050f,
                velX = facingSign * 0.006f,
                activeHitConsumed = false
            )
            return state.copy(
                ai = reactedAi,
                habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1),
                aiReadoutBanner = "IA leu seu ataque aéreo → Anti-Aéreo (DP) invencível!",
                aiDecisionCooldown = 14
            )
        }

        // 2. Player threw a fireball -> Roll through with invincibility or Super punish!
        if (player.action == FighterAction.SPECIAL_FIREBALL &&
            (habits.impossibleLock || habits.projectileAttempts >= 2 || adapt >= 0.75f)
        ) {
            if (ai.powerGauge >= 100 && dist > 0.25f) {
                val superProj = ArenaProjectile(
                    id = state.nextProjectileId,
                    fromPlayer = false,
                    x = (ai.x + facingSign * 0.07f).coerceIn(0.05f, 0.95f),
                    y = ai.y - 0.08f,
                    velX = facingSign * 0.036f,
                    damage = 220,
                    isSuper = true
                )
                return state.copy(
                    ai = ai.copy(
                        action = FighterAction.SUPER_MAX,
                        actionFramesLeft = 30,
                        invincibleFrames = 14,
                        powerGauge = ai.powerGauge - 100,
                        activeHitConsumed = false
                    ),
                    projectiles = state.projectiles + superProj,
                    nextProjectileId = state.nextProjectileId + 1,
                    habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1),
                    aiReadoutBanner = "IA adaptada a magia → SUPER MAX atravessando projétil!",
                    aiDecisionCooldown = 18
                )
            } else {
                return state.copy(
                    ai = ai.copy(
                        action = FighterAction.ROLL_EVADE,
                        actionFramesLeft = 18,
                        invincibleFrames = 16,
                        velX = facingSign * 0.024f,
                        activeHitConsumed = false
                    ),
                    habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1),
                    aiReadoutBanner = "IA previu sua magia → Rolamento para punir de perto!",
                    aiDecisionCooldown = 8
                )
            }
        }

        // 3. Repeated predictable pattern or Impossible mode close attack -> Perfect Parry or Reversal!
        if (dist < 0.28f && (habits.repeatedPatternStreak >= 1 || habits.impossibleLock || adapt >= 0.80f)) {
            val useParry = habits.repeatedPatternStreak >= 1 || (state.tickCount % 2L == 0L)
            return if (useParry) {
                state.copy(
                    ai = ai.copy(
                        action = FighterAction.PARRY,
                        actionFramesLeft = 14,
                        invincibleFrames = 0,
                        guardStance = if (playerIsLow) GuardStance.LOW else GuardStance.HIGH,
                        activeHitConsumed = false
                    ),
                    habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1),
                    aiReadoutBanner = "LEITURA DE PADRÃO (${habits.repeatedPatternStreak + 1}x) → Parry Perfeito!",
                    aiDecisionCooldown = 6
                )
            } else {
                state.copy(
                    ai = ai.copy(
                        action = FighterAction.SPECIAL_DP,
                        actionFramesLeft = 22,
                        invincibleFrames = 12,
                        velY = -0.044f,
                        activeHitConsumed = false
                    ),
                    habits = habits.copy(totalAiCounters = habits.totalAiCounters + 1),
                    aiReadoutBanner = "Pressão curta interceptada → Reversal invencível da IA!",
                    aiDecisionCooldown = 12
                )
            }
        }

        // Otherwise frame-1 guard
        if (dist < 0.30f) {
            return state.copy(
                ai = ai.copy(
                    action = FighterAction.BLOCKING,
                    actionFramesLeft = 14,
                    guardStance = if (playerIsLow) GuardStance.LOW else GuardStance.HIGH
                ),
                aiReadoutBanner = "IA leu altura do golpe → Defesa instantânea!"
            )
        }

        return state
    }

    private data class AiDecision(
        val updatedAi: FighterState,
        val spawnedProjectile: ArenaProjectile? = null,
        val banner: String? = null,
        val countedAsCounter: Boolean = false,
        val cooldownFrames: Int = 8
    )

    private fun decideAdaptiveAiAction(
        ai: FighterState,
        player: FighterState,
        projectiles: List<ArenaProjectile>,
        habits: PlayerHabitProfile,
        dist: Float
    ): AiDecision? {
        val adapt = habits.effectiveAdaptation
        val facingSign = if (ai.facingRight) 1f else -1f

        // React to incoming player projectile
        val incomingProj = projectiles.firstOrNull { it.fromPlayer && abs(it.x - ai.x) < 0.24f }
        if (incomingProj != null) {
            return if (ai.powerGauge >= 100 && adapt >= 0.78f) {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.SUPER_MAX,
                        actionFramesLeft = 30,
                        invincibleFrames = 14,
                        powerGauge = ai.powerGauge - 100,
                        activeHitConsumed = false
                    ),
                    spawnedProjectile = ArenaProjectile(
                        id = 0L,
                        fromPlayer = false,
                        x = (ai.x + facingSign * 0.07f).coerceIn(0.05f, 0.95f),
                        y = ai.y - 0.08f,
                        velX = facingSign * 0.036f,
                        damage = 220,
                        isSuper = true
                    ),
                    banner = "IA anulou sua magia com SUPER MAX!",
                    countedAsCounter = true,
                    cooldownFrames = 18
                )
            } else {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.ROLL_EVADE,
                        actionFramesLeft = 18,
                        invincibleFrames = 16,
                        velX = facingSign * 0.024f,
                        activeHitConsumed = false
                    ),
                    banner = "IA rolou pelo projétil para encurtar distância!",
                    countedAsCounter = true,
                    cooldownFrames = 8
                )
            }
        }

        // Anti-air if player jumps toward AI
        if (player.isAirborne && dist < 0.30f) {
            return AiDecision(
                updatedAi = ai.copy(
                    action = FighterAction.SPECIAL_DP,
                    actionFramesLeft = 24,
                    invincibleFrames = 14,
                    velY = -0.050f,
                    velX = facingSign * 0.005f,
                    activeHitConsumed = false
                ),
                banner = "Anti-Aéreo automático contra seu pulo!",
                countedAsCounter = true,
                cooldownFrames = 14
            )
        }

        // Whiff punish or pressure if player is recovering
        val playerRecovering = player.isBusy && player.actionFramesLeft in 4..14
        if (playerRecovering && dist < 0.36f) {
            return if (ai.powerGauge >= 100 && (habits.impossibleLock || adapt >= 0.85f)) {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.SUPER_MAX,
                        actionFramesLeft = 30,
                        invincibleFrames = 12,
                        powerGauge = ai.powerGauge - 100,
                        activeHitConsumed = false
                    ),
                    spawnedProjectile = ArenaProjectile(
                        id = 0L,
                        fromPlayer = false,
                        x = (ai.x + facingSign * 0.07f).coerceIn(0.05f, 0.95f),
                        y = ai.y - 0.08f,
                        velX = facingSign * 0.034f,
                        damage = 220,
                        isSuper = true
                    ),
                    banner = "WHIFF PUNISH! IA puniu sua recuperação com SUPER!",
                    countedAsCounter = true,
                    cooldownFrames = 16
                )
            } else {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.SPECIAL_RUSH,
                        actionFramesLeft = 20,
                        velX = facingSign * 0.022f,
                        activeHitConsumed = false
                    ),
                    banner = "Whiff Punish! IA puniu golpe no vazio!",
                    countedAsCounter = true,
                    cooldownFrames = 10
                )
            }
        }

        // Close range mixup pressure
        if (dist <= 0.16f) {
            val action = if (player.action == FighterAction.BLOCKING && ai.comboCounter % 2 == 0) {
                FighterAction.ATTACK_HEAVY
            } else {
                FighterAction.ATTACK_LIGHT
            }
            return AiDecision(
                updatedAi = ai.copy(
                    action = action,
                    actionFramesLeft = if (action == FighterAction.ATTACK_LIGHT) 11 else 17,
                    velX = 0f,
                    activeHitConsumed = false
                ),
                cooldownFrames = if (habits.impossibleLock) 5 else 8
            )
        }

        // Mid range rush or fireball zoning
        if (dist in 0.17f..0.40f) {
            return if (habits.projectileAttempts >= 2 || adapt >= 0.80f) {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.SPECIAL_RUSH,
                        actionFramesLeft = 18,
                        velX = facingSign * 0.020f,
                        activeHitConsumed = false
                    ),
                    banner = "IA avançou com Investida Especial para pressionar!",
                    cooldownFrames = 12
                )
            } else {
                AiDecision(
                    updatedAi = ai.copy(
                        action = FighterAction.WALK_FWD,
                        velX = facingSign * (0.008f + adapt * 0.004f)
                    ),
                    cooldownFrames = 4
                )
            }
        }

        // Far range: zone with fireball or dash in
        return if (dist > 0.40f && ai.comboCounter % 3 == 0) {
            AiDecision(
                updatedAi = ai.copy(
                    action = FighterAction.SPECIAL_FIREBALL,
                    actionFramesLeft = 20,
                    velX = 0f,
                    activeHitConsumed = false
                ),
                spawnedProjectile = ArenaProjectile(
                    id = 0L,
                    fromPlayer = false,
                    x = (ai.x + facingSign * 0.08f).coerceIn(0.05f, 0.95f),
                    y = ai.y - 0.08f,
                    velX = facingSign * 0.026f,
                    damage = 90,
                    isSuper = false
                ),
                cooldownFrames = 18
            )
        } else {
            AiDecision(
                updatedAi = ai.copy(
                    action = FighterAction.WALK_FWD,
                    velX = facingSign * (0.009f + adapt * 0.004f)
                ),
                cooldownFrames = 4
            )
        }
    }

    private fun advancePhysics(f: FighterState): FighterState {
        var nextX = (f.x + f.velX).coerceIn(0.08f, 0.92f)
        var nextY = f.y + f.velY
        var nextVelY = f.velY
        var nextVelX = f.velX

        if (nextY < FighterState.GROUND_Y || nextVelY < 0f) {
            nextVelY += 0.0044f
            if (nextY >= FighterState.GROUND_Y) {
                nextY = FighterState.GROUND_Y
                nextVelY = 0f
                if (f.action == FighterAction.JUMP) {
                    nextVelX = 0f
                }
            }
        } else {
            nextY = FighterState.GROUND_Y
            nextVelY = 0f
        }

        val nextFramesLeft = (f.actionFramesLeft - 1).coerceAtLeast(0)
        val nextInv = (f.invincibleFrames - 1).coerceAtLeast(0)
        val nextFlash = (f.hitFlashFrames - 1).coerceAtLeast(0)

        val nextAction = when {
            nextFramesLeft > 0 -> f.action
            nextY < FighterState.GROUND_Y -> FighterAction.JUMP
            f.action in setOf(
                FighterAction.ATTACK_LIGHT,
                FighterAction.ATTACK_HEAVY,
                FighterAction.SPECIAL_FIREBALL,
                FighterAction.SPECIAL_DP,
                FighterAction.SPECIAL_RUSH,
                FighterAction.ROLL_EVADE,
                FighterAction.BLOCKING,
                FighterAction.PARRY,
                FighterAction.HITSTUN,
                FighterAction.KNOCKDOWN,
                FighterAction.SUPER_MAX
            ) -> {
                nextVelX = 0f
                FighterAction.IDLE
            }
            else -> f.action
        }

        val nextCombo = if (nextAction == FighterAction.IDLE && f.action == FighterAction.HITSTUN) {
            f.comboCounter
        } else {
            f.comboCounter
        }

        return f.copy(
            x = nextX,
            y = nextY,
            velX = nextVelX,
            velY = nextVelY,
            action = nextAction,
            actionFramesLeft = nextFramesLeft,
            invincibleFrames = nextInv,
            hitFlashFrames = nextFlash,
            comboCounter = nextCombo
        )
    }

    private fun applyHitToFighter(
        target: FighterState,
        damage: Int,
        launch: Boolean,
        pushDir: Float
    ): FighterState {
        return target.copy(
            hp = (target.hp - damage).coerceAtLeast(0),
            x = (target.x + pushDir).coerceIn(0.08f, 0.92f),
            velY = if (launch) -0.040f else target.velY,
            action = if (launch) FighterAction.KNOCKDOWN else FighterAction.HITSTUN,
            actionFramesLeft = if (launch) 24 else 14,
            hitFlashFrames = 10,
            invincibleFrames = 0,
            comboCounter = 0
        )
    }

    private fun isAiGuarding(
        ai: FighterState,
        player: FighterState,
        habits: PlayerHabitProfile
    ): Boolean {
        if (ai.action == FighterAction.HITSTUN || ai.action == FighterAction.KNOCKDOWN) return false
        if (ai.isBusy && ai.action != FighterAction.BLOCKING) return false
        if (habits.impossibleLock) return true
        val heightMatch = ai.guardStance == player.guardStance || habits.effectiveAdaptation >= 0.72f
        return heightMatch
    }

    private fun isFighterBlocking(f: FighterState, isLowAttack: Boolean): Boolean {
        if (f.action != FighterAction.BLOCKING) return false
        return !isLowAttack || f.guardStance == GuardStance.LOW
    }

    private fun isPlayerHoldingBack(player: FighterState, directionNumpad: Int): Boolean {
        if (player.isBusy || player.isAirborne) return false
        return if (player.facingRight) {
            directionNumpad in listOf(4, 1)
        } else {
            directionNumpad in listOf(6, 3)
        }
    }

    private fun attackReach(action: FighterAction): Float = when (action) {
        FighterAction.ATTACK_LIGHT -> 0.17f
        FighterAction.ATTACK_HEAVY -> 0.21f
        FighterAction.SPECIAL_DP -> 0.22f
        FighterAction.SPECIAL_RUSH -> 0.23f
        FighterAction.SUPER_MAX -> 0.28f
        else -> 0.16f
    }

    private fun meleeDamage(action: FighterAction): Int = when (action) {
        FighterAction.ATTACK_LIGHT -> 48
        FighterAction.ATTACK_HEAVY -> 92
        FighterAction.SPECIAL_DP -> 135
        FighterAction.SPECIAL_RUSH -> 125
        FighterAction.SUPER_MAX -> 240
        else -> 40
    }

    private val ATTACKING_ACTIONS = setOf(
        FighterAction.ATTACK_LIGHT,
        FighterAction.ATTACK_HEAVY,
        FighterAction.SPECIAL_FIREBALL,
        FighterAction.SPECIAL_DP,
        FighterAction.SPECIAL_RUSH,
        FighterAction.SUPER_MAX
    )

    private val MELEE_ATTACK_ACTIONS = setOf(
        FighterAction.ATTACK_LIGHT,
        FighterAction.ATTACK_HEAVY,
        FighterAction.SPECIAL_DP,
        FighterAction.SPECIAL_RUSH,
        FighterAction.SUPER_MAX
    )
}
