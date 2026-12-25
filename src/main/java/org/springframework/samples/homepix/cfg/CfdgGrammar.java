package org.springframework.samples.homepix.cfg;

import java.util.List;
import java.util.Map;

public record CfdgGrammar(String name, String startshape, Modifier startModifiers,
						  Map<String, ShapeDef> shapes, List<String> primitives)
{

}
