package com.sky.transition;

import java.util.Objects;

/**
 * 状态转移三元组
 * 只声明规则,不执行、不含任何业务上下文
 * 并发正确性由调用方的条件更新保证, 例如: UPDATE ... WHERE status = ?
 *
 * @param <S>   状态枚举类型
 * @param <E>   事件枚举类型
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public record Transition<S extends Enum<S>, E extends Enum<E>>(S from, E event, S to) {
    public Transition {
        Objects.requireNonNull(from, "状态机配置错误: from 状态不能为空");
        Objects.requireNonNull(event, "状态机配置错误: event 事件不能为空");
        Objects.requireNonNull(to, "状态机配置错误: to 状态不能为空");
    }
}
