package finance.service;

import finance.model.User;
import finance.storage.StorageException;
import finance.storage.UserRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AuthService {
    private final UserRepository repository;
    private final Map<String, User> users = new LinkedHashMap<>();

    public AuthService(UserRepository repository) {
        this.repository = repository;

        for (User user : repository.findAll()) {
            if (user.getLogin() != null) {
                users.put(user.getLogin(), user);
            }
        }
    }

    public ServiceResult register(String login, String password) {
        String loginError = validateLogin(login, "register anna secret");
        if (loginError != null) {
            return ServiceResult.fail(loginError);
        }

        if (password == null || password.isBlank()) {
            return ServiceResult.fail("Пароль не может быть пустым. Пример: register anna secret");
        }

        if (users.containsKey(login)) {
            return ServiceResult.fail("Пользователь " + login + " уже существует.");
        }

        users.put(login, new User(login, password));

        ServiceResult stored = save();
        if (!stored.isSuccess()) {
            users.remove(login);

            return stored;
        }

        return ServiceResult.ok("Пользователь " + login + " зарегистрирован.");
    }

    public ServiceResult login(String login, String password) {
        String loginError = validateLogin(login, "login anna secret");
        if (loginError != null) {
            return ServiceResult.fail(loginError);
        }

        User user = users.get(login);
        if (user == null) {
            return ServiceResult.fail("Пользователь " + login + " не найден.");
        }

        if (password == null || !password.equals(user.getPassword())) {
            return ServiceResult.fail("Неверный пароль.");
        }

        return ServiceResult.ok("Вход выполнен: " + login);
    }

    public ServiceResult save() {
        try {
            repository.save(new ArrayList<>(users.values()));

            return ServiceResult.ok("Пользователи сохранены.");
        } catch (StorageException exception) {
            return ServiceResult.fail("Не удалось сохранить пользователей: " + exception.getMessage());
        }
    }

    private String validateLogin(String login, String example) {
        if (login == null || login.isBlank()) {
            return "Логин не может быть пустым. Пример: " + example;
        }

        for (int i = 0; i < login.length(); i++) {
            char symbol = login.charAt(i);
            if (symbol != '_' && !Character.isLetterOrDigit(symbol)) {
                return "Логин может содержать только буквы, цифры и _. Пример: " + example;
            }
        }

        return null;
    }
}
