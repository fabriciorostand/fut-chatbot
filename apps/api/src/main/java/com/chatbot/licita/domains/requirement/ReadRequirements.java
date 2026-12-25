package com.chatbot.licita.domains.requirement;

import java.util.List;

public record ReadRequirements(

        List<ReadRequirement> requirements,

        List<ReadTeamRole> teamRoles

) {

    public ReadRequirements {
        requirements = requirements == null ? List.of() : requirements;
        teamRoles = teamRoles == null ? List.of() : teamRoles;
    }

    public record ReadRequirement(String file, RequirementCategory category, String description, int page) {
    }

    public record ReadTeamRole(String file,
                               String role,
                               String quantity,
                               String qualifications,
                               ProofMoment proofMoment,
                               int page) {
    }

}
