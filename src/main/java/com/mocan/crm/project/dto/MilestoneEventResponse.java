package com.mocan.crm.project.dto;

import java.time.Instant;

import com.mocan.crm.project.DesignMilestone;
import com.mocan.crm.project.MilestoneEventType;

public record MilestoneEventResponse(
		DesignMilestone milestone,
		MilestoneEventType type,
		String note,
		Long createdById,
		String createdByName,
		Instant createdAt) {
}
