package com.rivocaption.editor

/**
 * Pure gate policy: only official Play installations receive a blocking prompt,
 * and only while validated internet and a NEWER Play version are confirmed.
 */
internal object RivoPlayUpdatePolicy {
    fun isPlayInstaller(installerPackage: String?): Boolean =
        installerPackage == "com.android.vending"

    fun requiresUpdate(
        validatedOnline: Boolean,
        fromGooglePlay: Boolean,
        newerVersionAvailable: Boolean,
        playUpdateInProgress: Boolean
    ): Boolean =
        validatedOnline && fromGooglePlay &&
            (newerVersionAvailable || playUpdateInProgress)

    fun mayLaunchImmediately(
        required: Boolean,
        allowedByPlay: Boolean,
        alreadyAutoLaunched: Boolean
    ): Boolean = required && allowedByPlay && !alreadyAutoLaunched
}
