package com.example;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;


/**
 * Minimal reproducer for a regression in
 * {@code org.hibernate.internal.util.GenericsHelper}.
 *
 * <p>Symptom: bootstrapping a {@link SessionFactory} fails with
 * {@code IllegalArgumentException: <Class> is is not a subtype of <Class>}
 * (note the duplicated word "is is" in Hibernate's own message) whenever a
 * generic {@code @MappedSuperclass} declares any persistent (column-mapped)
 * attribute - even one whose type does not depend on the type parameter.
 *
 * <p>Stack trace (abridged):
 * <pre>
 *   org.hibernate.internal.util.GenericsHelper.typeArguments(GenericsHelper.java:158)
 *   org.hibernate.internal.util.GenericsHelper.collectTypeArguments(GenericsHelper.java:53)
 *   org.hibernate.internal.util.GenericsHelper.actualInheritedMemberType(GenericsHelper.java:47)
 *   org.hibernate.internal.util.GenericsHelper.actualMemberType(GenericsHelper.java:32)
 *   org.hibernate.boot.model.convert.internal
 *       .AutoApplicableConverterDescriptorStandardImpl
 *       .getAutoAppliedConverterDescriptorForAttribute(...)
 *   ...
 *   org.hibernate.boot.model.internal.EntityBinder
 *       .processIdPropertiesIfNotAlready(EntityBinder.java:1092)
 * </pre>
 *
 * <p>Affected version: 7.3.2.Final (also reproduces with other 7.3.x).
 * Last known good: 7.2.x.
 *
 * <p>Note: the construct under test is JPA-spec compliant
 * (Jakarta Persistence 3.2 &sect; 2.11.2 explicitly shows generic
 * mapped superclasses) and worked on previous Hibernate releases.
 */
class GenericMappedSuperclassBugTest {

  @Test
  void should_build_session_factory_for_generic_mapped_superclass_with_persistent_field() {
    var configuration = new Configuration()
        .setProperty("hibernate.connection.url", "jdbc:h2:mem:bug;DB_CLOSE_DELAY=-1")
        .setProperty("hibernate.connection.driver_class", "org.h2.Driver")
        .setProperty("hibernate.connection.username", "sa")
        .setProperty("hibernate.connection.password", "")
        .setProperty("hibernate.dialect", "org.hibernate.dialect.H2Dialect")
        .setProperty("hibernate.hbm2ddl.auto", "create-drop")
        .setProperty("hibernate.show_sql", "false")
        .addAnnotatedClass(AbstractBase.class)
        .addAnnotatedClass(ConcreteEntity.class)
        // An auto-apply converter is required to trigger the path through
        // AutoApplicableConverterDescriptorStandardImpl -> GenericsHelper.
        // The converter does not need to match any attribute - merely being
        // registered is enough for the auto-apply check to run on every
        // persistent attribute, including those of the generic mapped
        // superclass, which is what tickles the bug.
        .addAttributeConverter(UuidConverter.class, true)
        ;

    try (SessionFactory sf = configuration.buildSessionFactory()) {
      // Bootstrapping is enough; the bug throws during metadata build.
      System.out.println("Created session factory successfully");
    } catch (Throwable ex) {
      Assertions.fail("Failed to create session factory",ex);
    }
  }
}
