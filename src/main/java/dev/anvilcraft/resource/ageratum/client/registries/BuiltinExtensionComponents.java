package dev.anvilcraft.resource.ageratum.client.registries;

import dev.anvilcraft.resource.ageratum.client.feat.markdown.MDExtensionComponentFactory;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDBlockComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDDirectoryComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDEntityComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDInteractiveDemoComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDItemComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDLatexComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDNBTStructureComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDNoticeBoxComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDRecipeComponent;
import dev.anvilcraft.resource.ageratum.client.feat.markdown.component.extend.MDRowComponent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 内置扩展组件注册。
 *
 * <p>提供 info、tip、warning、danger 四种提示框类型。</p>
 */
@SuppressWarnings("unused")
public final class BuiltinExtensionComponents {
    /**
     * info 提示框组件工厂注册项。
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> INFO =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "info",
            () -> context -> new MDNoticeBoxComponent(MDNoticeBoxComponent.NoticeType.INFO, context.renderedContent())
        );

    /**
     * tip 提示框组件工厂注册项。
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> TIP =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "tip",
            () -> context -> new MDNoticeBoxComponent(MDNoticeBoxComponent.NoticeType.TIP, context.renderedContent())
        );

    /**
     * warning 提示框组件工厂注册项。
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> WARNING =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "warning",
            () -> context -> new MDNoticeBoxComponent(MDNoticeBoxComponent.NoticeType.WARNING, context.renderedContent())
        );

    /**
     * danger 提示框组件工厂注册项。
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> DANGER =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "danger",
            () -> context -> new MDNoticeBoxComponent(MDNoticeBoxComponent.NoticeType.DANGER, context.renderedContent())
        );


    /**
     * 自动目录扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <directory>} 或 {@code <directory/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> DIRECTORY =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "directory",
            () -> MDDirectoryComponent::parse
        );

    /**
     * 配方扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <recipe id="namespace:path"/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> RECIPE =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "recipe",
            () -> MDRecipeComponent::parse
        );

    /**
     * 结构 NBT 扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <structure id="namespace:path"/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> STRUCTURE =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "structure",
            () -> MDNBTStructureComponent::parse
        );

    /**
     * 物品扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <item id="namespace:path"/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> ITEM =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "item",
            () -> MDItemComponent::parse
        );

    /**
     * 方块扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <block id="namespace:path"/>}。</p>
     * <p>渲染方块对应的物品形式（即背包中看到的方块物品图标）。
     * 若方块没有对应物品（如技术性方块），则不渲染。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> BLOCK =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "block",
            () -> MDBlockComponent::parse
        );

    /**
     * 实体扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <entity id="namespace:path"/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> ENTITY =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "entity",
            () -> MDEntityComponent::parse
        );

    /**
     * LaTeX 扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <latex formula="..."/>}。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> LATEX =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "latex",
            () -> MDLatexComponent::parse
        );

    /**
     * 行组件扩展组件注册项。
     *
     * <p>对应 Markdown 扩展标签：{@code <row>...</row>} 或 {@code ::: row\n...\n:::}。</p>
     * <p>将内部的子组件以水平方式（并排）渲染。</p>
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> ROW =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register(
            "row",
            () -> MDRowComponent::parse
        );

    /**
     * 注册手册交互滑块示例标签 {@code <interactive_demo/>}。
     */
    public static final DeferredHolder<MDExtensionComponentFactory, MDExtensionComponentFactory> INTERACTIVE_DEMO =
        AgeratumRegistries.EXTENSION_COMPONENT_FACTORIES.register("interactive_demo", () -> MDInteractiveDemoComponent::parse);

    private BuiltinExtensionComponents() {
    }

    /**
     * 触发类加载，确保静态注册项初始化。
     */
    public static void init() {
    }
}

