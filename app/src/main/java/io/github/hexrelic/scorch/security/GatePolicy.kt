package io.github.hexrelic.scorch.security

import io.github.hexrelic.scorch.security.BiometricGate.Availability

/**
 * One rule for both gates (the launch lock and the confirmation before a destructive job).
 *
 * If the device can authenticate, ask. If it cannot (no screen lock, no enrolled biometric,
 * no usable hardware), the gate has nothing to check against, so it steps aside instead of
 * leaving the user on a lock screen with no button and no way to reach Settings. A phone
 * with no screen lock is already open to whoever holds it; refusing to start would protect
 * nothing.
 */
object GatePolicy {

    enum class Decision { PROMPT, PASS }

    fun decide(availability: Availability): Decision = when (availability) {
        // androidx documents BIOMETRIC_STATUS_UNKNOWN as "try to authenticate anyway".
        Availability.AVAILABLE, Availability.UNKNOWN -> Decision.PROMPT
        Availability.NOT_ENROLLED,
        Availability.NO_HARDWARE,
        Availability.TEMPORARILY_UNAVAILABLE,
        -> Decision.PASS
    }
}
