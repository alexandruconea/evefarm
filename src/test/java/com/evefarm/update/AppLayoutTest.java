package com.evefarm.update;

import com.evefarm.util.Platform;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppLayoutTest {

    @ParameterizedTest
    @CsvSource({
            "WINDOWS, C:\\Games\\IsolatedTech\\IsolatedTech.exe, IsolatedTech-1.4.0-win64.zip, IsolatedTech.exe",
            "WINDOWS, C:\\Games\\EVEFarm\\EVEFarm.exe, EVEFarm-1.4.0-win64.zip, EVEFarm.exe",
            "WINDOWS, c:\\games\\evefarm\\evefarm.exe, EVEFarm-1.4.0-win64.zip, EVEFarm.exe",
            "WINDOWS, C:\\EVEFarm\\IsolatedTech.exe, IsolatedTech-1.4.0-win64.zip, IsolatedTech.exe",
            "WINDOWS, '', IsolatedTech-1.4.0-win64.zip, IsolatedTech.exe",
            "LINUX, /home/pilot/IsolatedTech/bin/IsolatedTech, IsolatedTech-1.4.0-linux-x64.tar.gz, bin/IsolatedTech",
            "LINUX, /home/pilot/Applications/EVEFarm/bin/EVEFarm, EVEFarm-1.4.0-linux-x64.tar.gz, bin/EVEFarm",
            "LINUX, /home/pilot/EVEFarm/bin/IsolatedTech, IsolatedTech-1.4.0-linux-x64.tar.gz, bin/IsolatedTech"})
    void aCopyKeepsTheNamesOfTheFilesItWasInstalledWith(Platform platform, String startedFrom, String asset,
                                                        String launcher) {
        AppLayout layout = AppLayout.of(platform, "amd64", startedFrom).orElseThrow();

        assertEquals(asset, layout.assetName("1.4.0"));
        assertEquals(launcher, layout.launcher());
    }

    @Test
    void thereIsNoPackageForOtherSystems() {
        assertEquals(Optional.empty(), AppLayout.of(Platform.LINUX, "aarch64", ""));
        assertEquals(Optional.empty(), AppLayout.of(Platform.MAC, "x86_64", ""));
        assertEquals(Optional.of(AppLayout.LINUX), AppLayout.of(Platform.LINUX, "x86_64", ""));
    }
}
