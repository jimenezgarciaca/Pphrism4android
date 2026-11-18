package ua.com.radiokot.photoprism.extension

import io.github.oshai.kotlinlogging.KLogger
import io.github.oshai.kotlinlogging.KotlinLogging

fun Any.kLogger(name: String): KLogger = KotlinLogging.logger("$name@${Integer.toHexString(hashCode())}")