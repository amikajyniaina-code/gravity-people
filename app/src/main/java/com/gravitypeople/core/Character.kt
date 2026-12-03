package com.gravitypeople.core

enum class CState { IDLE, WALK, RUN, GREET, STUMBLE, AIR, FALLING, LYING, GETUP }

/** Traits de caractère : différences subtiles de comportement et de physique. */
class Personality(
    val name: String,
    val speed: Float,        // multiplicateur de vitesse de marche
    val agility: Float,      // 0.5..1.4 : capacité à garder l'équilibre
    val clumsiness: Float,   // 0..1 : bruit d'équilibre, trébuchements spontanés
    val caution: Float,      // 0..1 : évite les bords
    val sociability: Float,  // 0..1 : salue les autres
    val impulsivity: Float,  // 0..1 : sauts et courses spontanés
    val recovery: Float,     // multiplicateur du temps passé au sol
    val colorIndex: Int,
    val accessory: Int
)

object Personalities {
    fun preset(i: Int): Personality = when (i % 5) {
        0 -> Personality("Tomo", 1.30f, 0.95f, 0.55f, 0.15f, 0.3f, 0.7f, 0.8f, 0, 2)
        1 -> Personality("Lila", 1.00f, 1.10f, 0.25f, 0.85f, 0.6f, 0.2f, 1.0f, 1, 3)
        2 -> Personality("Bao", 0.70f, 1.30f, 0.20f, 0.50f, 0.4f, 0.1f, 1.3f, 2, 1)
        3 -> Personality("Zed", 1.15f, 0.70f, 0.85f, 0.10f, 0.2f, 0.9f, 0.7f, 3, 0)
        else -> Personality("Mina", 0.95f, 1.00f, 0.40f, 0.45f, 0.95f, 0.4f, 1.0f, 4, 4)
    }

    fun random(rng: Rng, index: Int): Personality = Personality(
        "P$index", rng.range(0.7f, 1.3f), rng.range(0.7f, 1.3f), rng.range(0.15f, 0.8f),
        rng.nextFloat(), rng.nextFloat(), rng.nextFloat(), rng.range(0.7f, 1.3f),
        rng.nextInt(8), rng.nextInt(5)
    )
}

/** Dimensions du squelette (unités monde). L'origine du personnage est le bassin. */
object Dim {
    const val LEG1 = 0.23f
    const val LEG2 = 0.23f
    const val ARM1 = 0.16f
    const val ARM2 = 0.15f
    const val TORSO = 0.30f
    const val NECK = 0.05f
    const val HEAD_R = 0.15f
    const val STAND = 0.425f
}

/** État complet d'un personnage : corps physique + équilibre + intentions. */
class Character(val id: Int, val p: Personality) {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    /** Inclinaison du corps par rapport à l'axe « haut » de la gravité (rad, >0 = vers +t). */
    var phi = 0f; var omega = 0f
    var state = CState.IDLE; var stateTime = 0f
    var facing = 1f; var faceRel = 1f
    var walkPhase = 0f; var walkBlend = 0f; var runBlend = 0f
    var grounded = false; var hasGround = false; var groundTime = 0f; var airTime = 0f
    var gnx = 0f; var gny = -1f; var gqx = 0f; var gqy = 0f
    var bestNU = -1f; var impact = 0f
    var axx = 0f; var axy = -1f
    var intentDir = 0f; var intentRun = false; var intentJump = false
    var driveActive = false; var driveDvT = 0f; var vtBefore = 0f
    var greetTimer = 0f; var surprise = 0f; var modeTimer = 0f; var brainTimer = 0f
    var socialCooldown = 0f; var turnCooldown = 0f; var jumpCooldown = 0f
    var fallSide = 1f; var lyingTime = 0f; var recoverTime = 1f; var getupProgress = 0f
    var landSquash = 0f; var calmTimer = 0f; var stepHalf = 0
    var prevUAng = 0f; var hasPrevU = false
    var arrived = false
    var lastBump = -10f
    val seed: Float = (id * 37 % 101) / 101f

    fun turnTo(f: Float) { if (f != facing) { facing = f; faceRel = -1f } }
}
