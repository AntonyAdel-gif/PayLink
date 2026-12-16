package com.paylink.fees.port.out;

import com.paylink.fees.domain.Promotion;
import java.util.List;
import java.util.UUID;

/** Stores zero-fee promotions (table fees.promotions). */
public interface PromotionRepository {

    List<Promotion> findByBillerId(UUID billerId);

    List<Promotion> findAll();

    Promotion save(Promotion promotion);
}
