package lol.pyr.znpcsplus.skin;
import lol.pyr.znpcsplus.api.skin.SkinDescriptor;
import lol.pyr.znpcsplus.api.skin.SkinDescriptorFactory;
import lol.pyr.znpcsplus.skin.cache.MojangSkinCache;
import lol.pyr.znpcsplus.skin.descriptor.MirrorDescriptor;
import lol.pyr.znpcsplus.skin.descriptor.NameFetchingDescriptor;
import lol.pyr.znpcsplus.skin.descriptor.PrefetchedDescriptor;
import lol.pyr.znpcsplus.skin.descriptor.UUIDFetchingDescriptor;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.UUID;

public class SkinDescriptorFactoryImpl implements SkinDescriptorFactory {
    private final MojangSkinCache skinCache;
    private final MirrorDescriptor mirrorDescriptor;

    public SkinDescriptorFactoryImpl(MojangSkinCache skinCache) {
        this.skinCache = skinCache;
        mirrorDescriptor = new MirrorDescriptor(skinCache);
    }

    // A skin that couldn't be downloaded can't be shown or saved
    private static SkinDescriptor orNull(PrefetchedDescriptor descriptor) {
        return descriptor == null || descriptor.getSkin() == null ? null : descriptor;
    }

    @Override
    public SkinDescriptor createMirrorDescriptor() {
        return mirrorDescriptor;
    }

    @Override
    public SkinDescriptor createRefreshingDescriptor(String playerName) {
        return new NameFetchingDescriptor(skinCache, playerName);
    }

    @Override
    public SkinDescriptor createRefreshingDescriptor(UUID playerUUID) {
        return new UUIDFetchingDescriptor(skinCache, playerUUID);
    }

    @Override
    public SkinDescriptor createStaticDescriptor(String playerName) {
        return orNull(PrefetchedDescriptor.forPlayer(skinCache, playerName).join());
    }

    @Override
    public SkinDescriptor createStaticDescriptor(String texture, String signature) {
        return new PrefetchedDescriptor(new SkinImpl(texture, signature));
    }

    @Override
    public SkinDescriptor createUrlDescriptor(String url, String variant) {
        try {
            return createUrlDescriptor(new URL(url), variant);
        } catch (MalformedURLException e) {
            return null;
        }
    }

    @Override
    public SkinDescriptor createUrlDescriptor(URL url, String variant) {
        return orNull(PrefetchedDescriptor.fromUrl(skinCache, url, variant).join());
    }

    @Override
    public SkinDescriptor createFileDescriptor(String path) {
        try {
            return orNull(PrefetchedDescriptor.fromFile(skinCache, path).join());
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
}
