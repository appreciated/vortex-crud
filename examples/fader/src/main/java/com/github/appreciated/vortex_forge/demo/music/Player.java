package com.github.appreciated.vortex_forge.demo.music;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.dom.Element;

import java.util.List;
import java.util.function.Consumer;

import static com.github.appreciated.vortex_forge.demo.music.MusicShell.*;
import static io.github.dr0idbot.vlucide.LucideIcon.*;

final class Player extends Div {
    private final Element audio = new Element("audio");
    private final Div info = box("now");
    private List<Song> queue;
    private int index;
    private boolean counted;

    Player(List<Song> initial, Consumer<Song> onPlayed) {
        queue = initial;
        addClassName("player");
        audio.setAttribute("controls", true);
        audio.setAttribute("preload", "metadata");
        audio.addEventListener("playing", e -> {
            if (!counted) {
                counted = true;
                onPlayed.accept(queue.get(index));
            }
        });
        audio.addEventListener("ended", e -> {
            if (index + 1 < queue.size()) play(queue, index + 1);
            else counted = false;
        });
        audio.addEventListener("error", e -> Notification.show(getTranslation("music.not-playable")));
        add(info, icon(getTranslation("music.previous-track"), SKIP_BACK, () -> skip(-1)));
        getElement().appendChild(audio);
        add(icon(getTranslation("music.next-track"), SKIP_FORWARD, () -> skip(1)));
        load();
    }

    private void skip(int direction) {
        play(queue, Math.floorMod(index + direction, queue.size()));
    }

    void play(List<Song> items, int start) {
        queue = List.copyOf(items);
        index = start;
        load();
        audio.executeJs("this.load(); this.play().catch(() => {})");
    }

    private void load() {
        counted = false;
        var song = queue.get(index);
        var album = song.release();
        info.removeAll();
        info.add(cover(album), box("names", new Span(song.title()),
                new Anchor("library?view=artist&q=" + album.artistId(), album.artist())),
                new Span((index + 1) + " / " + queue.size()));
        audio.setAttribute("src", "audio/" + song.key());
        audio.setAttribute("aria-label", song.title());
    }
}
