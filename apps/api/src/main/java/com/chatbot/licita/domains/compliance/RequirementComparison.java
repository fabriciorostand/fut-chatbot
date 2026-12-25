package com.chatbot.licita.domains.compliance;

import com.chatbot.licita.domains.requirement.RequirementEntity;

public record RequirementComparison(RequirementEntity requirement, ComplianceSituation situation, String reason) {
}
