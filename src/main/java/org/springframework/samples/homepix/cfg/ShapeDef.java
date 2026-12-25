package org.springframework.samples.homepix.cfg;

import java.util.List;

public record ShapeDef(
	List<List<Reference>> alternatives,
	Loop loop)
{

}          // loop nullable
