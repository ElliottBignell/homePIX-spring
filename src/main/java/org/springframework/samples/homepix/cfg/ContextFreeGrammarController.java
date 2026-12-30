package org.springframework.samples.homepix.cfg;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.ui.Model;

@Controller
@RequestMapping("/graphics/cfg")
public class ContextFreeGrammarController {

	@GetMapping("/")
	public String page(Model model) throws IOException {

		ClassPathResource resource = new ClassPathResource("static/resources/cfg/explode.json");
		String json = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		model.addAttribute("mandalaJson", json);

		return "graphics/cfg";
	}
}
