package com.avicare.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.avicare.common.security.principal.FarmRole;
import com.avicare.common.security.principal.UserRole;
import com.avicare.identity.domain.User;
import com.avicare.identity.service.AccountDeletionService;
import com.avicare.tenancy.domain.Farm;
import com.avicare.tenancy.domain.UserFarm;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Deleting one's account must take what was typed to the assistant with it. {@code assistant_audit}
 * keeps each question verbatim and, like {@code assistant_pending_actions}, references farm and
 * user by id without a foreign key (ADR-008): neither the farm's delete cascade nor the
 * anonymisation reached them, so the questions outlived the account.
 */
@SpringBootTest
@Testcontainers
@Transactional
class AccountDeletionAssistantErasureIT {

  private static final String PASSWORD = "Test1234!";

  @Container
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void props(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.flyway.enabled", () -> "true");
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
  }

  @Autowired private AccountDeletionService accountDeletionService;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private EntityManager em;

  @Test
  void deletingAnAccount_erasesItsAssistantHistoryAndThatOfTheFarmsItOwned() {
    User leaving = user("leaving@example.com");
    User colleague = user("colleague@example.com");
    Farm owned = farm("Ferme du partant", leaving);
    Farm other = farm("Ferme du collegue", colleague);
    // FARMER, not OWNER: the colleague's farm survives, only the leaver's own turns on it go.
    membership(other, leaving, FarmRole.FARMER);
    membership(owned, colleague, FarmRole.FARMER);

    turn(owned, leaving, "combien de poulets morts ce matin ?");
    turn(other, leaving, "le stock d'aliment chez mon patron ?");
    turn(owned, colleague, "question du collegue sur la ferme effacee");
    turn(other, colleague, "question du collegue sur sa propre ferme");
    claim(owned, leaving);
    claim(other, leaving);
    claim(other, colleague);
    em.flush();

    accountDeletionService.deleteOwnAccount(leaving.getId(), PASSWORD);
    em.flush();
    em.clear();

    assertThat(texts()).containsExactly("question du collegue sur sa propre ferme");
    assertThat(claimOwners()).containsExactly(colleague.getId());
  }

  private User user(String email) {
    User u = new User();
    u.setEmail(email);
    u.setPasswordHash(passwordEncoder.encode(PASSWORD));
    u.setFullName(email);
    u.setRole(UserRole.USER);
    em.persist(u);
    return u;
  }

  private Farm farm(String name, User owner) {
    Farm f = new Farm();
    f.setName(name);
    f.setCreatedBy(owner.getId());
    em.persist(f);
    em.flush();
    membership(f, owner, FarmRole.OWNER);
    return f;
  }

  private void membership(Farm farm, User user, FarmRole role) {
    UserFarm m = new UserFarm();
    m.setFarmId(farm.getId());
    m.setUserId(user.getId());
    m.setRole(role);
    em.persist(m);
  }

  private void turn(Farm farm, User user, String text) {
    em.createNativeQuery(
            "INSERT INTO assistant_audit (farm_id, user_id, text, kind) VALUES (?, ?, ?, 'ANSWER')")
        .setParameter(1, farm.getId())
        .setParameter(2, user.getId())
        .setParameter(3, text)
        .executeUpdate();
  }

  private void claim(Farm farm, User user) {
    em.createNativeQuery(
            "INSERT INTO assistant_pending_actions (claim_id, farm_id, user_id, action, expires_at)"
                + " VALUES (gen_random_uuid()::text, ?, ?, 'MORTALITY', NOW() + INTERVAL '5 minutes')")
        .setParameter(1, farm.getId())
        .setParameter(2, user.getId())
        .executeUpdate();
  }

  @SuppressWarnings("unchecked")
  private List<String> texts() {
    return em.createNativeQuery("SELECT text FROM assistant_audit").getResultList();
  }

  private List<Long> claimOwners() {
    return ((List<?>)
            em.createNativeQuery("SELECT user_id FROM assistant_pending_actions").getResultList())
        .stream().map(id -> ((Number) id).longValue()).toList();
  }
}
