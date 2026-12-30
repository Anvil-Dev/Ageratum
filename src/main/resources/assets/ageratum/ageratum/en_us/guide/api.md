---
title: API Reference
navigation:
  title: API Reference
---

# Ageratum API Reference

## Core Classes

### MDDocument

Document model containing front matter and component list.

```java
public record MDDocument(
    @Nullable Identifier sourceLocation,
    Map<String, Object> frontMatter,
    List<MDComponent> components
)
```

#### Common Methods

- `String getTitle()` - Get document title
- `Optional<String> getSourceFileName()` - Get source file name
- `List<MDComponent> components()` - Get component list

### GuideScreen

Document reading interface.

```java
public class GuideScreen extends Screen {
    public GuideScreen(Identifier documentLocation, List<MDComponent> components)
    public void setAnchor(@Nullable String anchor)
}
```

### GuideDocumentLoader

Document loading utility.

```java
public static class GuideDocumentLoader {
    public static Optional<Identifier> resolveExistingLocation(
        ResourceManager resourceManager,
        String namespace,
        String languageCode,
        @Nullable String fileArgument
    )
    
    public static List<String> listFiles(
        ResourceManager resourceManager,
        String namespace,
        String languageCode
    )
}
```

## Extension Points

### MDExtensionComponentFactory

Custom component factory interface.

```java
@FunctionalInterface
public interface MDExtensionComponentFactory {
    MDComponent create(MDExtensionContext context);
}
```

### MDExtensionContext

Extension component context.

- `List<MDComponent> renderedContent()` - Parsed child elements
- `Map<String, String> params()` - Tag attributes

### Interactive Markdown components

Register the Markdown tag through the existing extension registry. Its `MDComponent` can override `createInteractiveComponent(MDComponentHost)` to create one `MDInteractiveComponent` for each top-level occurrence. Return `null` to keep the existing callbacks. The instance owns mutable state and releases its resources in `removed()`. It survives scrolling, resizing, and changes to zoom, font, and theme.

Measure with the width and viewport height passed to `getHeight`. Call `invalidateLayout()` when the preferred height changes. The viewport clips drawing, while the whole component can be scrolled. An instance can access its `MDRenderContext` through the host during `extractRenderState`.

Mouse events use local positions and drag deltas. Use `toScreen` to convert a local point to Minecraft GUI coordinates. If an instance consumes a press, it receives the matching release even outside the viewport. Handle early cancellation in `mouseCaptureLost()`. Use `requestFocus()` and `clearFocus()` to control where keystrokes, characters, and IME preedit go.

If the configuration depends on a separate resource, return an equality-comparable value for that resource from `interactiveContentRevision()`. A changed value remounts the page on resource reload even if the Markdown stays the same.

See the [interactive sliders](../examples/interactive) for a working example. Top-level blocks support interactive instances. Containers such as `<row>` keep their existing child callbacks.

## Navigation

- [Markdown Syntax](introduction)
- [Advanced Features](advanced)
- [Back to Homepage](../../index)

