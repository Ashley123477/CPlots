package com.ashley.cplots.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public class CPlotsMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
        // Not used
    }

    @Override
    public String getRefMapperConfig() {
        return null; // Not used
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if(mixinClassName.equals("com.ashley.cplots.mixin.TaczBulletMixin") || mixinClassName.equals("com.ashley.cplots.mixin.TaczExplosionFireMixin")) {
            return LoadingModList.get().getMods().stream().anyMatch(mod -> mod.getModId().equals("tacz"));
        }
        // Only apply CorpseNBTMixin if the 'corpse' mod is loaded
        if (mixinClassName.equals("com.ashley.cplots.mixin.CorpseNBTMixin")) {
            return LoadingModList.get().getMods().stream().anyMatch(mod -> mod.getModId().equals("corpse"));
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        // Not used
    }

    @Override
    public List<String> getMixins() {
        return null; // Not used
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // Not used
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // Not used
    }
}
