package com.orders.service;

import com.orders.entity.WalletEntity;
import lombok.Getter;

/**
 * Outcome of {@link WalletService#createWalletForUser}: the user's wallet and whether this call created it
 * ({@code false} means the wallet already existed and was returned unchanged).
 */
@Getter
public class WalletCreationResult {

    private final WalletEntity wallet;
    private final boolean created;

    public WalletCreationResult(WalletEntity wallet, boolean created) {
        this.wallet = wallet;
        this.created = created;
    }
}
