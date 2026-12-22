package com.chatbot.bula.domains.compliance;

import com.chatbot.bula.domains.requirement.RequirementEntity;

public record RequirementComparison(RequirementEntity requirement, ComplianceSituation situation, String reason) {
}
