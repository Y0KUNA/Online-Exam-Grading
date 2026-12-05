package vn.edu.examgrading.identity.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.edu.examgrading.identity.domain.UserAccount;
import vn.edu.examgrading.identity.domain.UserRole;
import vn.edu.examgrading.identity.repository.UserAccountRepository;

class IdentityAuthServiceTest {
    @Test
    void bootstrapCouncil_createsCouncilAccountWithConfiguredName() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        PasswordEncoder passwords = mock(PasswordEncoder.class);
        when(users.countByRoleAndActiveTrue(UserRole.COUNCIL)).thenReturn(0L);
        when(passwords.encode("12345678")).thenReturn("encoded-password");
        IdentityAuthService service = new IdentityAuthService(users, passwords, null,
            "https://identity.local", 15, true, 5, 15);

        service.bootstrapCouncil("council", "12345678", "Hội đồng chấm thi");

        verify(users).countByRoleAndActiveTrue(UserRole.COUNCIL);
        org.mockito.ArgumentCaptor<UserAccount> account = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(users).save(account.capture());
        assertEquals("council", account.getValue().username());
        assertEquals("Hội đồng chấm thi", account.getValue().fullName());
        assertEquals(UserRole.COUNCIL, account.getValue().role());
    }
}
