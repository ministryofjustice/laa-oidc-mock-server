package uk.gov.mockserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
    "mock.access-token.audience=document-parser",
    "mock.access-token.client-roles.bulk-claim-client=DocumentParser.Process"
})
class AccessTokenClaimsTest {
  @Autowired private WebApplicationContext context;

  @Test
  void clientCredentialsTokenContainsConfiguredAudienceAndClientRole() throws Exception {
    var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    String body = mvc.perform(post("/oauth2/token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .header("Authorization", "Basic " + Base64.getEncoder().encodeToString(
                "bulk-claim-client:secret".getBytes(StandardCharsets.UTF_8)))
            .param("grant_type", "client_credentials")
            .param("scope", "profile"))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    var json = JsonMapper.builder().build();
    String token = json.readTree(body).path("access_token").asString();
    var claims = json.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
    assertThat(claims.path("aud").toString()).contains("document-parser");
    assertThat(claims.path("roles").toString()).contains("DocumentParser.Process");
  }
}
