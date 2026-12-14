package com.paylink.fees.port.in;

import java.util.List;

import com.paylink.fees.port.in.dto.CreatePromotionCommand;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.PromotionView;
import com.paylink.fees.port.in.dto.SetFeeRuleCommand;

/** FR-24: admin edits fee rules and promotions without redeploying. Every change is audited. */
public interface ManageFeeRulesUseCase {

    List<FeeRuleView> listFeeRules();

    FeeRuleView setFeeRule(SetFeeRuleCommand command);

    List<PromotionView> listPromotions();

    PromotionView createPromotion(CreatePromotionCommand command);
}
