package com.quizapp.gui;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.image.BaseMultiResolutionImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;

// S15: the LANtern logo for the desktop app. The pictures are inside the jar, in src/main/resources/logo.
public final class Logo {

    private Logo() { }

    // The logo next to a title. size = 16, 32, 64 or 128. The picture of twice the size is used on sharp (Retina) screens.
    static Icon icon(int size) {
        return new ImageIcon(new BaseMultiResolutionImage(load("icon-" + size), load("icon-" + size * 2)));
    }

    // Several sizes: the computer picks the best one for the title bar, the taskbar, Alt-Tab ...
    static List<Image> windowImages() {
        return Stream.of(16, 32, 64, 128, 256).map(size -> load("icon-" + size)).toList();
    }

    // On a Mac the Dock would show Java's own icon when the app is started from IntelliJ. Other systems may not allow this.
    public static void showInDock() {
        if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(load("dock"));
        }
    }

    private static Image load(String name) {
        try (InputStream in = Logo.class.getResourceAsStream("/logo/" + name + ".png")) {
            if (in == null) {
                throw new IllegalStateException("The picture /logo/" + name + ".png is missing from the app.");
            }
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the picture " + name, e);
        }
    }
}
