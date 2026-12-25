package org.springframework.samples.homepix.cfg;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class GrammarController {
	/*
	@GetMapping(value = "/grammar", produces = MediaType.APPLICATION_JSON_VALUE)
	public CfdgGrammar grammar() {
		return new CfdgGrammar(
			"cfdg-example", "F",
			new Modifier(null, null, null, null, 40.0, null, null, null),
			Map.of(
				"F", new ShapeDef(List.of(
					List.of(new Reference("E", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("F", new Modifier(null,null,null,0.333,null,null,null)))
				)),
				"D", new ShapeDef(List.of(
					List.of(new Reference("E", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("F", new Modifier(null,null,null,0.333,null,null,null)))
				)),
				"E", new ShapeDef(List.of(
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null))),
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null))),
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null))),
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null))),
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null))),
					List.of(new Reference("C", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("D", new Modifier(1.0,null,37.0,0.9,null,null,null,null)))
				)),
				"A", new ShapeDef(List.of(
					List.of(new Reference("E", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("F", new Modifier(null,null,null,0.333,null,null,null)))
				)),
				"C", new ShapeDef(List.of(
					List.of(new Reference("E", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("F", new Modifier(null,null,null,0.333,null,null,null)))
				)),
				"B", new ShapeDef(List.of(
					List.of(new Reference("E", new Modifier(null,null,null,null,null,null,null,null))),
					List.of(new Reference("F", new Modifier(null,null,null,0.333,null,null,null)))
				))
			),
			List.of("CIRCLE"));

	public MyData loadData() throws IOException {
		Resource resource = new ClassPathResource("data.json");
		ObjectMapper mapper = new ObjectMapper();
		return mapper.readValue(resource.getInputStream(), MyData.class);
	}
	}
	 */
}
