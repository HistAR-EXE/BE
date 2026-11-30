package com.histar.be.feedback;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FeedbackTopicListTest {

    @Test
    void publicReviewsExposeOnlyKnownTopicsInStoredOrder() {
        assertThat(FeedbackController.topicList("ar,performance, content,pricing,tour"))
                .containsExactly("ar", "performance", "content", "pricing", "tour");
        assertThat(FeedbackController.topicList("ai,unknown,ai")).containsExactly("ai");
    }

    @Test
    void emptyOrMissingTopicsGiveAnEmptyList() {
        assertThat(FeedbackController.topicList("")).isEmpty();
        assertThat(FeedbackController.topicList(null)).isEmpty();
    }
}
