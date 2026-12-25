package com.chatbot.licita.domains.costsheet;

import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;

public record DescribedCostSheet(UploadedFileEntity uploadedFile, String description) {
}
