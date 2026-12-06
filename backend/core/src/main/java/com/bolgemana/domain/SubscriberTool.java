package com.bolgemana.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "subscriber_tools")
public class SubscriberTool {

    @Embeddable
    public record Id(Long subscriberId, Long toolId) {
    }

    @EmbeddedId
    private Id id;

    protected SubscriberTool() {
    }

    public SubscriberTool(Long subscriberId, Long toolId) {
        this.id = new Id(subscriberId, toolId);
    }

    public Long getToolId() {
        return id.toolId();
    }
}
