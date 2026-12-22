package com.chatbot.bula.domains.requirement;

import java.util.List;

public record ReadRequirements(

        List<ReadRequirement> requirements

) {

    public ReadRequirements {
        requirements = requirements == null ? List.of() : requirements;
    }

    public record ReadRequirement(String file, RequirementCategory category, String description, int page) {
    }

}
