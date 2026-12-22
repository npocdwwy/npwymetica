package cc.npwymetica.mixin;

import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Screen.class)
public interface ScreenAccessor {
    @Accessor("width") int npwymetica$getWidth();
    @Accessor("height") int npwymetica$getHeight();
    @Invoker("addDrawableChild")
    <T extends Element & Drawable & Selectable> T npwymetica$addDrawableChild(T drawableElement);
}
