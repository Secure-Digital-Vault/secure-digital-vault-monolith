CREATE TABLE `users` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `created_at` DATETIME(6) NOT NULL,
    `email` VARCHAR(254) NOT NULL,
    `enabled` BIT(1) NOT NULL,
    `password` VARCHAR(255) NOT NULL,
    `role` ENUM('ADMIN', 'USER') NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,
    `username` VARCHAR(30) NOT NULL,

    PRIMARY KEY (`id`),

    UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
    UNIQUE KEY `UKr43af9ap4edm43mmtq01oddj6` (`username`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE `documents` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `content_type` VARCHAR(100) NOT NULL,
    `created_at` DATETIME(6) NOT NULL,
    `file_size` BIGINT NOT NULL,
    `original_name` VARCHAR(255) NOT NULL,
    `owner_id` BIGINT NOT NULL,
    `storage_path` VARCHAR(500) NOT NULL,
    `stored_name` VARCHAR(100) NOT NULL,
    `updated_at` DATETIME(6) NOT NULL,

    PRIMARY KEY (`id`),

    KEY `idx_documents_owner_created` (`owner_id`, `created_at`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci;