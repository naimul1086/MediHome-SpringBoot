package com.medihome.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "all_orders")
public class AllOrder extends BaseOrderRecord {
}
