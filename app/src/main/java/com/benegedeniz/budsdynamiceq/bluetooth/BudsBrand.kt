package com.benegedeniz.budsdynamiceq.bluetooth

import java.util.UUID

/** Who made a pair, which decides the language it speaks. */
enum class BudsBrand {
    SAMSUNG,
    SOUNDCORE;

    companion object {
        /** Soundcore's own service. Its last five digits differ by model. */
        private val SERVICE = UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e700000")
        private const val MODEL_DIGITS = 0xFFFFFL

        private fun isSoundcore(service: UUID) = service.mostSignificantBits == SERVICE.mostSignificantBits &&
            service.leastSignificantBits and MODEL_DIGITS.inv() == SERVICE.leastSignificantBits

        /** The service decides, since people rename their earbuds; the name only helps while the services are not known yet. */
        fun of(name: String?, services: Collection<UUID>): BudsBrand =
            if (services.any(::isSoundcore) || name.orEmpty().trim().startsWith("soundcore", ignoreCase = true)) SOUNDCORE else SAMSUNG

        fun soundcoreService(services: Collection<UUID>): UUID = services.firstOrNull(::isSoundcore) ?: BudsWire.STANDARD.serviceUuid
    }
}
