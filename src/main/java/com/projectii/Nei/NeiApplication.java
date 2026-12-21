package com.projectii.Nei;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.Theme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@Theme("nei")
@Push
public class NeiApplication implements AppShellConfigurator {

	@Override
	public void configurePage(AppShellSettings settings) {
		settings.addFavIcon("icon", "META-INF/resources/icons/cat.png", "256x256");
		settings.addLink("shortcut icon", "META-INF/resources/icons/cat.png");
	}

	// The desktop shell (Electron) starts this server and opens the windows,
	// so Java no longer opens any window itself.
	public static void main(String[] args) {
		SpringApplication.run(NeiApplication.class, args);
	}
}