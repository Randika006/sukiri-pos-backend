package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.Printer;

/** Published in the transaction that saves a print job. The printer is told only after the commit. */
public record PrintJobQueued(Printer printer) {
}
