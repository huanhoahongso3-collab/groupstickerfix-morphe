package dhp.tpl.groupstickerfix.spotify;

import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;

public class SpotifyPorterDuffColorFilter extends PorterDuffColorFilter {
    public SpotifyPorterDuffColorFilter(int color, PorterDuff.Mode mode) {
        super(SpotifyMonet.transformColor(color), mode);
    }
}
