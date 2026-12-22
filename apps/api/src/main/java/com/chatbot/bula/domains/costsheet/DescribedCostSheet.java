package com.chatbot.bula.domains.costsheet;

import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;

public record DescribedCostSheet(UploadedFileEntity uploadedFile, String description) {
}
