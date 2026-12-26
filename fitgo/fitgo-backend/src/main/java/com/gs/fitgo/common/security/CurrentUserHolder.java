package com.gs.fitgo.common.security;

/** 当前用户上下文（CMP-01），由批次 1 的 JwtAuthenticationFilter 写入 ThreadLocal。 */
public final class CurrentUserHolder {
    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private CurrentUserHolder() {}

    public static void set(CurrentUser user) { HOLDER.set(user); }
    public static CurrentUser get() { return HOLDER.get(); }
    public static void clear() { HOLDER.remove(); }

    public static class CurrentUser {
        private final Long userId;
        private final String role;
        private final String tokenId;

        public CurrentUser(Long userId, String role, String tokenId) {
            this.userId = userId;
            this.role = role;
            this.tokenId = tokenId;
        }
        public Long getUserId() { return userId; }
        public String getRole() { return role; }
        public String getTokenId() { return tokenId; }
    }
}
