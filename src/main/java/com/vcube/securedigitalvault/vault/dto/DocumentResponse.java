package com.vcube.securedigitalvault.vault.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DocumentResponse {
	private Long id;
	private String originalName;
	private String contentType;
	private long fileSize;
	private LocalDateTime createdAt;
}
