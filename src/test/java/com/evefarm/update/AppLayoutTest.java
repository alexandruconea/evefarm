package com.evefarm.update;

import com.evefarm.util.Platform;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppLayoutTest {

    @Test
    void everySystemHasItsPackageAndItsLauncher() {
        AppLayout windows = AppLayout.forPlatform(Platform.WINDOWS, "amd64").orElseThrow();
        AppLayout linux = AppLayout.forPlatform(Platform.LINUX, "x86_64").orElseThrow();

        assertEquals("IsolatedTech-1.4.0-win64.zip", windows.assetName("1.4.0"));
        assertEquals("IsolatedTech.exe", windows.launcher());
        assertEquals("IsolatedTech-1.4.0-linux-x64.tar.gz", linux.assetName("1.4.0"));
        assertEquals("bin/IsolatedTech", linux.launcher());
    }

    @Test
    void thereIsNoPackageForOtherSystems() {
        assertEquals(Optional.empty(), AppLayout.forPlatform(Platform.LINUX, "aarch64"));
        assertEquals(Optional.empty(), AppLayout.forPlatform(Platform.MAC, "x86_64"));
    }
}
