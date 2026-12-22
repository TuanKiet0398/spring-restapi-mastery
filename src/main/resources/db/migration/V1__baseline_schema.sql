-- Baseline: the schema Hibernate had generated in the dev database before Flyway was introduced.
-- Constraint names are kept as generated so later migrations work on both baselined and fresh databases.

CREATE TABLE companies (
  id bigint NOT NULL AUTO_INCREMENT,
  address varchar(255) DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  description text,
  logo varchar(255) DEFAULT NULL,
  name varchar(255) NOT NULL,
  updated_at datetime(6) DEFAULT NULL,
  version bigint NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE roles (
  id bigint NOT NULL AUTO_INCREMENT,
  created_at datetime(6) NOT NULL,
  description varchar(255) DEFAULT NULL,
  name varchar(100) NOT NULL,
  updated_at datetime(6) DEFAULT NULL,
  version bigint NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE permissions (
  id bigint NOT NULL AUTO_INCREMENT,
  api_path varchar(255) NOT NULL,
  created_at datetime(6) NOT NULL,
  method varchar(10) NOT NULL,
  module varchar(100) NOT NULL,
  name varchar(100) NOT NULL,
  updated_at datetime(6) DEFAULT NULL,
  version bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY idx_permissions_path_method (api_path, method)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE users (
  id bigint NOT NULL AUTO_INCREMENT,
  address varchar(255) DEFAULT NULL,
  age int DEFAULT NULL,
  avatar varchar(255) DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  email varchar(255) NOT NULL,
  gender enum('FEMALE','MALE','OTHER') DEFAULT NULL,
  name varchar(100) NOT NULL,
  password varchar(255) DEFAULT NULL,
  updated_at datetime(6) DEFAULT NULL,
  company_id bigint DEFAULT NULL,
  version bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY UK6dotkott2kjsp8vw4d0m25fb7 (email),
  KEY FKin8gn4o1hpiwe6qe4ey7ykwq7 (company_id),
  CONSTRAINT FKin8gn4o1hpiwe6qe4ey7ykwq7 FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_role (
  user_id bigint NOT NULL,
  role_id bigint NOT NULL,
  KEY FKt7e7djp752sqn6w22i6ocqy6q (role_id),
  KEY FKj345gk1bovqvfame88rcx7yyx (user_id),
  CONSTRAINT FKj345gk1bovqvfame88rcx7yyx FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT FKt7e7djp752sqn6w22i6ocqy6q FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE permission_role (
  role_id bigint NOT NULL,
  permission_id bigint NOT NULL,
  KEY FK6mg4g9rc8u87l0yavf8kjut05 (permission_id),
  KEY FK3vhflqw0lwbwn49xqoivrtugt (role_id),
  CONSTRAINT FK3vhflqw0lwbwn49xqoivrtugt FOREIGN KEY (role_id) REFERENCES roles (id),
  CONSTRAINT FK6mg4g9rc8u87l0yavf8kjut05 FOREIGN KEY (permission_id) REFERENCES permissions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
  id bigint NOT NULL AUTO_INCREMENT,
  created_at datetime(6) NOT NULL,
  device_info varchar(255) DEFAULT NULL,
  expires_at datetime(6) NOT NULL,
  ip_address varchar(45) DEFAULT NULL,
  revoked bit(1) NOT NULL,
  token varchar(512) NOT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY UKghpmfn23vmxfu3spu3lfg4r2d (token),
  KEY idx_refresh_tokens_user (user_id),
  KEY idx_refresh_tokens_expires (expires_at),
  CONSTRAINT FK1lih5y2npsf8u5o3vhdb9y0os FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
