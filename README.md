# Hibernate ORM `GenericsHelper` bug reproducer

Minimal, self-contained reproducer for an `IllegalArgumentException`
thrown by `org.hibernate.internal.util.GenericsHelper` when bootstrapping
a `SessionFactory` that contains a generic `@MappedSuperclass` with a
persistent attribute and at least one `@Converter(autoApply = true)`
in the same persistence unit.

## Versions

- Hibernate ORM **7.3.2.Final** (reproduces; also seen on other 7.3.x)
- Last known good: 7.2.x
- Java 21
- H2 in-memory database
- Plain Hibernate / JUnit 5 / Maven — no Spring, no Quarkus, no
  `persistence.xml`

## Run

```cmd
mvn test
```

## Expected
Test passes — `SessionFactory` builds successfully.

## Actual
Test fails during `Configuration.buildSessionFactory()` with:

```
java.lang.IllegalArgumentException:
  com.example.GenericMappedSuperclassBugTest$AbstractBase
  is is not a subtype of
  com.example.GenericMappedSuperclassBugTest$AbstractBase
    at org.hibernate.internal.util.GenericsHelper.typeArguments(GenericsHelper.java:158)
    at org.hibernate.internal.util.GenericsHelper.collectTypeArguments(GenericsHelper.java:53)
    at org.hibernate.internal.util.GenericsHelper.actualInheritedMemberType(GenericsHelper.java:47)
    at org.hibernate.internal.util.GenericsHelper.actualMemberType(GenericsHelper.java:32)
    at org.hibernate.boot.model.convert.internal
        .AutoApplicableConverterDescriptorStandardImpl
        .getAutoAppliedConverterDescriptorForAttribute(...)
    ...
    at org.hibernate.boot.model.internal.EntityBinder
        .processIdPropertiesIfNotAlready(EntityBinder.java:1092)
```

Note the duplicated word **"is is"** in Hibernate's own message — that
literal lives in `GenericsHelper.typeArguments`.

## Root cause

In `org.hibernate.internal.util.GenericsHelper`:

```java
private static Map<TypeVariable<?>, Type> collectTypeArguments(Class<?> declaringClass, Member member) {
    Class<?> memberOwner = member.getDeclaringClass();
    Type[] args = typeArguments(memberOwner, declaringClass);   // (*)
    ...
}

public static Type[] typeArguments(Class<?> clazz, Type subclazz) {
    if (clazz.getTypeParameters().length == 0) return EMPTY_TYPE_ARRAY;
    ParameterizedType pt = supertypeInstantiation(clazz, subclazz);
    if (pt == null)
        throw new IllegalArgumentException(
            subclazz.getTypeName() + " is is not a subtype of " + clazz.getName());
    return pt.getActualTypeArguments();
}
```

When the inspected member is declared on the **same** class currently
being introspected (e.g. `infoText` declared on `AbstractBase` while
metadata processing is at `AbstractBase` itself), call site `(*)` becomes:

```java
typeArguments(AbstractBase.class /* clazz */,
              AbstractBase.class /* subclazz, raw Class - not ParameterizedType */);
```

`supertypeInstantiation` requires the subtype to be a `ParameterizedType`
whose raw type equals `clazz`; a raw `Class<?>` equal to `clazz` does
not match that branch, so it walks the superclass / interfaces chain
looking for `AbstractBase` and never finds it parameterized → returns
`null` → the exception is thrown.

## Suggested fix

In `typeArguments` (or `supertypeInstantiation`), short-circuit when
`subclazz` is a raw `Class` and `subclazz == clazz`. In that case there
is no instantiation to discover; the resulting substitution map should
simply be empty so the member's generic type is returned unchanged.

Pseudocode at the top of `typeArguments`:

```java
if (subclazz instanceof Class<?> sc && sc == clazz) {
    // Same raw class - no substitution possible/needed.
    return EMPTY_TYPE_ARRAY; // or the type variables themselves
}
```

Also: please fix the duplicated `"is is"` in the error message text.

## Workarounds

Two known workarounds in user code:

1. Remove the `<K>` type parameter from the generic `@MappedSuperclass`
   (drop or replace it with `Object`); concrete subclasses can still
   declare their typed `getPrimaryId()` via Java covariant return.
2. Move the persistent attribute(s) out of the generic class into a
   non-generic intermediate `@MappedSuperclass` parent.

## Files

- `pom.xml`
- `src/test/java/com/example/GenericMappedSuperclassBugTest.java`
