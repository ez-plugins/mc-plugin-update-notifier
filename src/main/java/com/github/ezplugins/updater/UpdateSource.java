package com.github.ezplugins.updater;

import java.util.concurrent.CompletableFuture;

public interface UpdateSource {
    String getSourceName();

    UpdateResult checkNow();

    CompletableFuture<UpdateResult> checkNowAsync();
}
