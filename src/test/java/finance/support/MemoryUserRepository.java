package finance.support;

import finance.model.User;
import finance.storage.UserRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MemoryUserRepository implements UserRepository {
    private List<User> users = List.of();

    @Override
    public Optional<User> findByLogin(String login) {
        return findAll().stream()
                .filter(user -> login.equals(user.getLogin()))
                .findFirst();
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(users);
    }

    @Override
    public void save(List<User> users) {
        this.users = new ArrayList<>(users);
    }
}
