package com.chatbot.bula.domains.compliance;

import java.util.List;

public record Compliance(ReferenceDate referenceDate, List<RequirementComparison> comparisons) {
}
