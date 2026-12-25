package org.springframework.samples.homepix.cfg;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.IOException;
import java.util.Map;

@Controller
@RequestMapping("/graphics/cfg")
public class ContextFreeGrammarController {

	@GetMapping("/")
	public String welcome() throws IOException {
		return "graphics/cfg";
	}
}
