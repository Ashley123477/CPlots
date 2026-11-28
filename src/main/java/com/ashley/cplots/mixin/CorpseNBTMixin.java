package com.ashley.cplots.mixin;

import com.ashley.cplots.api.accessor.CorpseAccessor;
import de.maxhenkel.corpse.entities.CorpseEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CorpseEntity.class)
public abstract class CorpseNBTMixin implements CorpseAccessor {

    @Shadow private int age;

    @Override
    public int getAge() {
        return age;
    }

    @Override
    public void setAge(int amount) {
        age = amount;
    }
}
