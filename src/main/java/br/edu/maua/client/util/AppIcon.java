
package br.edu.maua.client.util;

import javax.swing.*;
import java.net.URL;

public final class AppIcon {

    private AppIcon() {
    }

    public static void apply(JFrame frame, String iconName) {
        URL iconURL = AppIcon.class.getResource(
            "/icons/" + iconName
        );

        if (iconURL == null) {
            System.err.println(
                "Ícone não encontrado: " + iconName
            );
            return;
        }

        frame.setIconImage(
            new ImageIcon(iconURL).getImage()
        );
    }
}
