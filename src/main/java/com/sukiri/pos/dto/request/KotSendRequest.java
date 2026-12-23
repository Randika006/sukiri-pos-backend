package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** @param requestKey made once for each press of Send, so that a repeat does not deduct stock again (KOT-09) */
public record KotSendRequest(@NotNull UUID requestKey) {
}
