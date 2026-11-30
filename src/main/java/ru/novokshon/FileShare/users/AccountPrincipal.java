package ru.novokshon.FileShare.users;

import org.springframework.security.core.authority.AuthorityUtils;

/** Данные для входа, привязанные к неизменяемому идентификатору учётной записи. */
public final class AccountPrincipal extends org.springframework.security.core.userdetails.User {
    private final long accountId;

    AccountPrincipal(User user) {
        super(user.getUsername(), user.getPasswordHash(), user.isEnabled(), true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().name()));
        this.accountId = user.getId();
    }

    /** {@return идентификатор учётной записи, под которой выполнен вход} */
    public long accountId() {
        return accountId;
    }
}
