package com.sky.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class OrderStatisticsVO implements Serializable {
    //待接单数量
    private Integer toBeConfirmed;

    // 已接单数量
    private Integer confirmed;

    // 待取餐数量
    private Integer readyForPickup;

    //派送中数量
    private Integer deliveryInProgress;
}
