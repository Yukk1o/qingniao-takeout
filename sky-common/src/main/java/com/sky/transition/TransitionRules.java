package com.sky.transition;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 状态流转规则表
 * 保证不可变(Immutable),线程安全。
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public final class TransitionRules<S extends Enum<S>, E extends Enum<E>> {

    /**
     * 流转规则集: from -> (event -> to)
     */
    private final Map<S, Map<E, S>> routes;

    /**
     * 终态集合，用于 O(1) 判断
     */
    private final Set<S> finalStates;

    /**
     * 构造状态流转规则表
     *
     * @param rules       全部转移规则
     * @param finalStates 明确的终态集合
     * @throws IllegalArgumentException 同一 from + event 声明了不同的 to
     */
    public TransitionRules(Collection<Transition<S, E>> rules, Collection<S> finalStates) {
        Map<S, Map<E, S>> build = new HashMap<>();

        // 1. 按 from 分组, 构造时一次性建索引
        rules.forEach((t -> {
            Map<E, S> byEvent = build.computeIfAbsent(t.from(), k -> new LinkedHashMap<>());
            S previous = byEvent.putIfAbsent(t.event(), t.to());
            if (previous != null) {
                throw new IllegalArgumentException(
                        "状态机规则配置重复: 状态 [" + t.from() + "] 触发事件 [" + t.event() + "] 指向了多个目标: " + previous + " / " + t.to());
            }
        }));

        // 2. 利用 Stream 和 Map.copyOf 实现深拷贝 + 冻结
        this.routes = build.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> Map.copyOf(entry.getValue())
                ));

        // 3. 冻结终态集合
        this.finalStates = finalStates == null ? Set.of() : Set.copyOf(finalStates);
    }

    /**
     * 判断是否可以从 from 转移到 to
     *
     * @param from 当前状态
     * @param to 目标状态
     * @return 是否可以流转
     */
    public boolean canTransit(S from, S to) {
        if (from == null || to == null) {
            return false;
        }
        Map<E, S> byEvent = routes.get(from);
        return byEvent != null && byEvent.containsValue(to);
    }

    /**
     * 判断是否可以从 from 通过 event 转移到 to
     *
     * @param from 当前状态
     * @param event 事件
     * @param to 目标状态
     * @return 是否可以流转
     */
    public boolean canTransit(S from, E event, S to) {
        if (from == null || event == null || to == null) {
            return false;
        }
        Map<E, S> byEvent = routes.get(from);
        return byEvent != null && to == byEvent.get(event);
    }

    /**
     * 计算目标状态
     *
     * @param from 当前状态
     * @param event 事件
     * @return 目标状态，如果无法流转则返回 Optional.empty()
     */
    public Optional<S> resolve(S from, E event) {
        if (from == null || event == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(routes.get(from))
                .map(byEvent -> byEvent.get(event));
    }

    /**
     * 判断当前状态是否为终态
     *
     * @param state 当前状态
     * @return 是否为终态
     */
    public boolean isFinal(S state) {
        return state != null && finalStates.contains(state);
    }

    /**
     * 获取当前状态下所有支持触发的事件集合
     *
     * @param state 当前状态
     * @return 支持的事件集合
     */
    public Set<E> eventsOf(S state) {
        if (state == null) {
            return Set.of();
        }
        Map<E, S> byEvent = routes.get(state);
        return byEvent == null ? Set.of() : byEvent.keySet();
    }
}
