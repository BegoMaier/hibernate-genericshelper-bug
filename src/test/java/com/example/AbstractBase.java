package com.example;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * Generic {@code @MappedSuperclass} with a single, plain persistent field
 * whose type ({@code String}) does <em>not</em> depend on {@code K}.
 * Removing the {@code <K>} type parameter (or moving {@code infoText} to a
 * non-generic mapped superclass) makes the bug disappear.
 */
@MappedSuperclass
public abstract class AbstractBase<K> {

  @Column(name = "info_text")
  String infoText;

  public abstract K getPrimaryId();

  public String getInfoText() {
    return infoText;
  }

  public void setInfoText(String infoText) {
    this.infoText = infoText;
  }
}
