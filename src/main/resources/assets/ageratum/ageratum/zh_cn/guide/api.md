---
title: API 参考
navigation:
  title: API 参考
---

# Ageratum API 参考

## 核心类

### MDDocument

文档模型，包含 front matter 和组件列表。

```java
public record MDDocument(
    @Nullable Identifier sourceLocation,
    Map<String, Object> frontMatter,
    List<MDComponent> components
)
```

#### 常用方法

- `String getTitle()` - 获取文档标题
- `Optional<String> getSourceFileName()` - 获取源文件名
- `List<MDComponent> components()` - 获取组件列表

### GuideScreen

文档阅读界面。

```java
public class GuideScreen extends Screen {
    public GuideScreen(Identifier documentLocation, List<MDComponent> components)
    public void setAnchor(@Nullable String anchor)
}
```

### GuideDocumentLoader

文档加载工具。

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

## 扩展点

### MDExtensionComponentFactory

自定义组件工厂接口。

```java
@FunctionalInterface
public interface MDExtensionComponentFactory {
    MDComponent create(MDExtensionContext context);
}
```

### MDExtensionContext

扩展组件上下文。

- `List<MDComponent> renderedContent()` - 已解析的子元素
- `Map<String, String> params()` - 标签属性

### 交互式 Markdown 组件

通过现有扩展注册机制注册标签，在 `MDComponent` 中覆写 `createInteractiveComponent(MDComponentHost)`。页面会为顶层标签的每一次出现创建独立的 `MDInteractiveComponent`。返回 `null` 会继续使用原有回调。交互状态由实例持有，滚动、调整窗口、缩放和切换字体或主题时都会保留。实例在 `removed()` 中释放资源。

`getHeight` 接收实际可用宽度和视口高度。如果组件高度改变，调用 `invalidateLayout()` 请求重新测量。超出视口的部分会裁剪，仍可滚动查看。在 `extractRenderState` 回调中可以通过宿主读取 `MDRenderContext`。

鼠标位置和拖动增量使用组件局部坐标。需要 Minecraft GUI 坐标时，使用 `toScreen` 转换。消费按下事件后，松开时即使指针在视口之外，实例也会收到对应按键的释放事件。提前取消时，处理 `mouseCaptureLost()`。调用 `requestFocus()` 和 `clearFocus()` 可以管理按键、字符和输入法预编辑的接收方。

若配置还依赖外部资源，可在 `interactiveContentRevision()` 中返回能按值比较的版本标识。资源重载时，即使 Markdown 未变，只要该标识变化，页面就会重新挂载。

[交互滑块](../examples/interactive) 展示了实际用法。首版交互实例仅在顶层块中挂载，`<row>` 等容器仍按原有方式调用子组件。

## 导航

- [Markdown 语法](introduction)
- [高级特性](advanced)
- [返回首页](../../index)

