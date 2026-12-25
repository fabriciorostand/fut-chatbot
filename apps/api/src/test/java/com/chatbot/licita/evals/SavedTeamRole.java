package com.chatbot.licita.evals;

record SavedTeamRole(String role, String quantity, String qualifications, String proofMoment, int page) {

    String describe() {
        return role + " · quantidade: " + (quantity == null ? "não fixada" : quantity) + " · " + proofMoment
                + " (p. " + page + ")\n  " + qualifications;
    }

}
