package finance.service;

import finance.support.MemoryUserRepository;
import finance.storage.JsonUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {
    @Test
    void registersAndLogsIn() {
        AuthService auth = new AuthService(new MemoryUserRepository());

        ServiceResult registered = auth.register("anna", "secret");
        ServiceResult loggedIn = auth.login("anna", "secret");

        assertTrue(registered.isSuccess());
        assertTrue(loggedIn.getMessage().contains("anna"));
    }

    @Test
    void rejectsDuplicateRegistration() {
        AuthService auth = new AuthService(new MemoryUserRepository());
        auth.register("anna", "secret");

        ServiceResult again = auth.register("anna", "secret");

        assertFalse(again.isSuccess());
        assertTrue(again.getMessage().contains("уже существует"));
    }

    @Test
    void rejectsWrongPassword() {
        AuthService auth = new AuthService(new MemoryUserRepository());
        auth.register("anna", "secret");

        ServiceResult login = auth.login("anna", "other");

        assertFalse(login.isSuccess());
        assertTrue(login.getMessage().contains("Неверный пароль"));
    }

    @Test
    void rejectsUnknownUser() {
        AuthService auth = new AuthService(new MemoryUserRepository());

        ServiceResult login = auth.login("anna", "secret");

        assertFalse(login.isSuccess());
        assertTrue(login.getMessage().contains("не найден"));
    }

    @Test
    void rejectsEmptyLoginAndPassword() {
        AuthService auth = new AuthService(new MemoryUserRepository());

        assertTrue(auth.register(" ", "secret").getMessage().contains("пустым"));
        assertTrue(auth.register("anna", " ").getMessage().contains("Пароль"));
    }

    @Test
    void rejectsLoginWithPathCharacters() {
        AuthService auth = new AuthService(new MemoryUserRepository());

        ServiceResult result = auth.register("a/b", "secret");

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("буквы"));
    }

    @Test
    void reloadsUsersAfterNewService(@TempDir Path dir) {
        JsonUserRepository repository = new JsonUserRepository(dir.resolve("users.json"));
        new AuthService(repository).register("анна", "secret");

        ServiceResult login = new AuthService(repository).login("анна", "secret");

        assertTrue(login.isSuccess());
    }
}
