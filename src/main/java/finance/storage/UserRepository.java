package finance.storage;

import finance.model.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findByLogin(String login);

    List<User> findAll();

    void save(List<User> users);
}
