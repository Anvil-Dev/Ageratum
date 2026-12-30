package dev.anvilcraft.resource.ageratum.client.layout;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Hard fallback, independent of resource packs (including a broken light.json). */
public final class LayoutDefaults {
    private LayoutDefaults() { }

    public static JsonObject light() {
        JsonObject layout = JsonParser.parseString("""
            {
              "screen":{"mode":"centered","min_margin":{"horizontal":32,"vertical":10},
                "padding":{"left":0,"top":0,"right":0,"bottom":0}},
              "panels":{
                "chapters":{"edge":"left","width":34,"visible":true,"sections":["tree"]},
                "tools":{"edge":"right","width":34,"visible":true,"spacing":10,"sections":["actions","bookmarks"]}},
              "tree":{"height":"fill","visible":true,"indent_per_level":10,"hover_shift":5,
                "collapse_mode":"auto","pinned_parent":true,"scroll_hint":true,
                "marquee":{"enabled":true,"speed":30,"pause_ms":800,"gap":24}},
              "bookmarks":{"height":"fill","visible":true,"show_add_button":true,
                "marquee":{"enabled":true,"speed":30,"pause_ms":800,"gap":24}},
              "actions":{"height":"auto","visible":true,"buttons":["close","share","return","dark"],
                "direction":"vertical","spacing":10,"align":"top"},
              "content":{"padding":{"left":15,"top":18,"right":15,"bottom":18},"rows_margin":5,
                "scrollbar":{"enabled":true,"width":6,"hit_width":12,"min_thumb_height":12,"auto_hide":true,"fade_distance":48},
                "background":{"location":"ageratum:gui/guide/light/guide","width":256,"height":232,"texture_size":256}},
              "textures":{},"colors":{"link":"#66CCFF","broken_link":"#FF5555",
                "zoom_panel":"#FFF7E7","zoom_track":"#C2B49B","zoom_thumb":"#8B7355","zoom_reset":"#86442C","zoom_reset_hover":"#A65432",
                "label_text_active":"#8B5A2B","label_text_clickable":"#5D4630","label_text_disabled":"#3F3F3F",
                "bookmark_text":"#5D4630","panel_text":"#5D4630",
                "background_gradient_start":"#C0101010","background_gradient_end":"#D0101010"},
              "interaction":{"scroll_step":16}
            }
            """).getAsJsonObject();
        applyTextures(layout, "light");
        return layout;
    }

    public static JsonObject dark() {
        JsonObject layout = GuideLayoutManager.merge(light(), JsonParser.parseString("""
            {"textures":{"scrollbar_thumb":{"tint":"#FFE8E0D0"},"scrollbar_track":{"tint":"#FF606A78"}},
             "colors":{"zoom_panel":"#333238","zoom_track":"#837D87","zoom_thumb":"#E8E0D0","zoom_reset":"#494654","zoom_reset_hover":"#575E7A",
              "content_text":"#E8E0D0","label_text_active":"#FFD75F",
              "label_text_clickable":"#E8E0D0","label_text_disabled":"#A0A0A0","bookmark_text":"#E8E0D0",
              "components":{"info":{"background":"#FF172B3A"},"tip":{"background":"#FF17382F"},
                "warning":{"background":"#FF3B2D17"},"danger":{"background":"#FF3B2024"},
                "code_block":{"text":"#D8DEE9","background":"#40202830","line_number":"#99AAAAAA"}}}}
            """).getAsJsonObject());
        applyTextures(layout, "dark");
        return layout;
    }

    private static void applyTextures(JsonObject layout, String theme) {
        String directory = "ageratum:gui/guide/" + theme + "/";
        layout.getAsJsonObject("content").getAsJsonObject("background").addProperty("location", directory + "guide");
        JsonObject textures = layout.getAsJsonObject("textures");
        for (String name : new String[]{"label_primary", "label_secondary", "label_bookmark", "button_close",
            "button_share", "button_return", "button_add", "button_empty", "button_up", "button_down", "button_dark", "button_import",
            "scrollbar_track", "scrollbar_thumb"}) {
            String resource = name.equals("button_return") ? "button_back" : name;
            JsonObject texture = textures.has(name) ? textures.getAsJsonObject(name) : new JsonObject();
            texture.addProperty("location", directory + resource);
            if (name.equals("button_import")) {
                texture.addProperty("width", 16);
                texture.addProperty("height", 16);
                texture.addProperty("texture_width", 16);
                texture.addProperty("texture_height", 32);
            }
            textures.add(name, texture);
        }
        JsonObject components = new JsonObject();
        String componentDirectory = "ageratum:gui/" + (theme.equals("dark") ? "dark/" : "") + "component/";
        JsonObject slot = new JsonObject();
        slot.addProperty("location", componentDirectory + "slot");
        components.add("item_slot", slot);
        for (String name : new String[]{"anvil", "arrow", "crafting_table", "ember_smithing_table", "furnace",
            "jewelcrafting_table", "plus", "slot", "slots_1n", "slots_2n", "slots_3n", "smithing_table", "stonecutter"}) {
            JsonObject texture = new JsonObject();
            texture.addProperty("location", componentDirectory + name);
            components.add("recipe_" + name, texture);
        }
        JsonObject projection = new JsonObject();
        projection.addProperty("location", directory + "button_projection");
        components.add("structure_button_projection", projection);
        textures.add("components", components);
    }
}
