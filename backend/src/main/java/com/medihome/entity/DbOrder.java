package com.medihome.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "dborders")
public class DbOrder extends BaseOrderRecord {
}
