package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.KotResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.entity.Kot;
import com.sukiri.pos.entity.PrintJob;

public final class KotMapper {

	private KotMapper() {
	}

	public static KotResponse toResponse(Kot kot, PrintJob lastPrint) {
		return new KotResponse(kot.getId(), kot.getType(), kot.getCreatedBy().getFullName(), kot.getCreatedAt(),
				toResponse(lastPrint));
	}

	public static PrintJobResponse toResponse(PrintJob job) {
		return new PrintJobResponse(job.getId(), job.getStatus(), job.getHeading(), job.getError(), job.getContent());
	}

}
