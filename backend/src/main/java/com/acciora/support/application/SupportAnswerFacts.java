package com.acciora.support.application;

import com.acciora.support.api.dto.SupportAnswerResponse;

public record SupportAnswerFacts(SupportAnswerResponse.FactsView facts, SupportAnswerResponse.DelayView delay) {
}
