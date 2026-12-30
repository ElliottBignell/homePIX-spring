package org.springframework.samples.homepix.cfg;

import org.springframework.ui.Model;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api")
public class GrammarController {

	@GetMapping("/your-page")
	public String page(Model model) throws IOException {

		ClassPathResource resource = new ClassPathResource("static/resources/cfg/mandala.json");
		String json = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		model.addAttribute("mandalaJson", json);
		return "your-template";
	}
}
