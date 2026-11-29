package dev.ryanhcode.sable.command.data_accessor;

import dev.ryanhcode.sable.api.command.SubLevelArgumentType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.ArgProvider;
import net.minecraft.server.commands.data.DataAccessor;

import java.util.Locale;

public class SubLevelDataAccessor implements DataAccessor {
    public static final ArgProvider.Factory<DataAccessor> PROVIDER = argument -> ArgProvider.create(
            "sub_level",
            () -> Commands.argument(argument, SubLevelArgumentType.singleSubLevel()),
            context -> new SubLevelDataAccessor((ServerSubLevel) SubLevelArgumentType.getSingleSubLevel(context, argument))
    );
    private final ServerSubLevel subLevel;

    public SubLevelDataAccessor(final ServerSubLevel subLevel) {
        this.subLevel = subLevel;
    }

    @Override
    public void setData(final CompoundTag compoundTag) {
        this.subLevel.setUserDataTag(compoundTag);
    }

    @Override
    public CompoundTag getData() {
        final CompoundTag userTag = this.subLevel.getUserDataTag();
        return userTag != null ? userTag : new CompoundTag();
    }

    @Override
    public Component getModifiedSuccess() {
        return Component.translatable("commands.data.sub_level.modified", this.subLevel.toString());
    }

    @Override
    public Component getPrintSuccess(final Tag tag) {
        return Component.translatable("commands.data.sub_level.query", this.subLevel.toString(), NbtUtils.toPrettyComponent(tag));
    }

    @Override
    public Component getPrintSuccess(final NbtPathArgument.NbtPath nbtPath, final double d, final int i) {
        return Component.translatable(
                "commands.data.sub_level.get", nbtPath.asString(), this.subLevel.toString(), String.format(Locale.ROOT, "%.2f", d), i
        );
    }}
