package com.lab.demo.config;

import io.awspring.cloud.secretsmanager.SecretsManagerPropertySource;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecretsManagerConfigTest {

	@Test
	void secretsManagerJsonResolvesPrefixedDatasourceProperties() {
		String secretJson = """
				{
				  "username": "admin",
				  "password": "test-db-password",
				  "host": "my-bookmark-dev-mysql.xxxxxxxxxxxx.ap-northeast-1.rds.amazonaws.com",
				  "port": 3306,
				  "dbname": "mybookmark"
				}
				""";

		SecretsManagerClient client = mock(SecretsManagerClient.class);
		when(client.getSecretValue(any(GetSecretValueRequest.class)))
				.thenReturn(GetSecretValueResponse.builder()
						.name("my-bookmark/dev/db-credentials")
						.secretString(secretJson)
						.build());

		SecretsManagerPropertySource propertySource =
				new SecretsManagerPropertySource("my-bookmark/dev/db-credentials?prefix=db.", client);
		propertySource.init();

		StandardEnvironment environment = new StandardEnvironment();
		environment.getPropertySources().addFirst(propertySource);

		String resolvedUrl = environment.resolveRequiredPlaceholders(
				"jdbc:mysql://${db.host}:${db.port:3306}/${db.dbname}?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
		);

		assertThat(resolvedUrl).isEqualTo(
				"jdbc:mysql://my-bookmark-dev-mysql.xxxxxxxxxxxx.ap-northeast-1.rds.amazonaws.com:3306/mybookmark?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
		);
		assertThat(environment.getProperty("db.username")).isEqualTo("admin");
		assertThat(environment.getProperty("db.password")).isEqualTo("MatKhauSieuKhoCuaNgai123!");
		verify(client).getSecretValue(GetSecretValueRequest.builder()
				.secretId("my-bookmark/dev/db-credentials")
				.build());
	}
}
