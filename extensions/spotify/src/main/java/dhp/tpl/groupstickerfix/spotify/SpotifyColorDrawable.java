package dhp.tpl.groupstickerfix.spotify;

import android.graphics.drawable.ColorDrawable;

public class SpotifyColorDrawable extends ColorDrawable {
    public SpotifyColorDrawable() {
        super();
    }

    public SpotifyColorDrawable(int color) {
        super(SpotifyMonet.transformColor(color));
    }
}
