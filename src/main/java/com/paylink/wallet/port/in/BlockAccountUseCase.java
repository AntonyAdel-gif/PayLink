package com.paylink.wallet.port.in;

import java.time.Instant;
import java.util.UUID;

/** FR-19 (velocity block for 10 minutes) and FR-21 (support blocks and unblocks). */
public interface BlockAccountUseCase {

    /** Blocks the account until {@code until}; null means until a support employee unblocks it. */
    void block(UUID userId, Instant until, String reason, UUID actorId);

    void unblock(UUID userId, UUID actorId);
}
