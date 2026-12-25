package com.chatbot.licita.evals;

record SavedClause(String topic, String description, int page, String riskLevel, String riskReason, String legalBasis) {

    String describe() {
        return riskLevel + " · " + topic + " · " + description + " (p. " + page + ")\n  Motivo: " + riskReason
                + (legalBasis == null ? "" : "\n  Fundamento: " + legalBasis);
    }

}
