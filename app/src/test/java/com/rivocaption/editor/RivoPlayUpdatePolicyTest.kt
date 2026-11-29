package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class RivoPlayUpdatePolicyTest {
    @Test fun blocksOnlyConfirmedPlayUpdatesWhileOnline() {
        val p = RivoPlayUpdatePolicy
        assertTrue(p.requiresUpdate(true,true,true,false))
        assertTrue(p.requiresUpdate(true,true,false,true))
        assertFalse(p.requiresUpdate(false,true,true,false))
        assertFalse(p.requiresUpdate(true,false,true,false))
        assertFalse(p.requiresUpdate(true,true,false,false))
    }
    @Test fun neverBlocksManuallyInstalledApk() {
        assertTrue(RivoPlayUpdatePolicy.isPlayInstaller("com.android.vending"))
        assertFalse(RivoPlayUpdatePolicy.isPlayInstaller("com.android.packageinstaller"))
        assertFalse(RivoPlayUpdatePolicy.isPlayInstaller("com.google.android.packageinstaller"))
        assertFalse(RivoPlayUpdatePolicy.isPlayInstaller("com.android.shell"))
        assertFalse(RivoPlayUpdatePolicy.isPlayInstaller(null))
    }
    @Test fun immediatePromptMustNotLoopAfterCancellation() {
        val p=RivoPlayUpdatePolicy
        assertTrue(p.mayLaunchImmediately(true,true,false))
        assertFalse(p.mayLaunchImmediately(true,true,true))
        assertFalse(p.mayLaunchImmediately(true,false,false))
        assertFalse(p.mayLaunchImmediately(false,true,false))
    }
}
