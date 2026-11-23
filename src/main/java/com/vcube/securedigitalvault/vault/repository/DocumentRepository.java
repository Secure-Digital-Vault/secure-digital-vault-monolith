package com.vcube.securedigitalvault.vault.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.vcube.securedigitalvault.vault.entity.Document;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
	// Find all documents belonging to a user
	List<Document> findAllByOwnerIdOrderByCreatedAtDesc(Long ownerId);

	// Find a particular document belonging to a particular user
	Optional<Document> findByIdAndOwnerId(Long id, Long ownerId);
}
