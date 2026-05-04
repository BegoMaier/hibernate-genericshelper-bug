package com.example;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "concrete_entity")
public class ConcreteEntity extends AbstractBase<Long> {

  @Id
  @Column(name = "id")
  Long id;

  @Override
  public Long getPrimaryId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }
}
