package com.bigsinger.tvsuite;

import com.bigsinger.tvinstaller.InstallFileProvider;

public final class GitHubProvider extends InstallFileProvider {
    @Override protected String cacheDirectory() {
        return "apks";
    }
}
