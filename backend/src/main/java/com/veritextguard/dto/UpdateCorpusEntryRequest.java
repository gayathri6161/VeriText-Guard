package com.veritextguard.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateCorpusEntryRequest(@NotNull Boolean enabled) {
}
