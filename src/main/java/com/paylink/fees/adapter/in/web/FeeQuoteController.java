package com.paylink.fees.adapter.in.web;

import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fees.port.in.dto.FeeQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** US-9 / FR-16: the fee and total for an amount, before the customer pays. */
@RestController
@RequestMapping("/api/v1/fees")
@Tag(name = "Fees")
public class FeeQuoteController {

    private final CalculateFeeUseCase calculateFee;

    public FeeQuoteController(CalculateFeeUseCase calculateFee) {
        this.calculateFee = calculateFee;
    }

    @GetMapping("/quote")
    @Operation(summary = "Fee and total for paying an amount to a service today")
    public FeeQuoteView quote(@RequestParam UUID serviceId, @RequestParam UUID billerId,
            @RequestParam BigDecimal amount) {
        Money money = Money.egp(amount);
        Money fee = calculateFee.calculateFee(new FeeQuery(serviceId, billerId, money, null));
        return new FeeQuoteView(money, fee, money.add(fee));
    }
}
