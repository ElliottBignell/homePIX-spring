package org.springframework.samples.homepix.cfg;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@AllArgsConstructor
@NoArgsConstructor
@Getter
public class Grammar {
	private String name;
	private List<String> nonterminals;
	private List<String> terminals;
	private String start;
	private Map<String, List<List<String>>> rules;  // S -> [ ["S","S"], ["a","S","b"], [] ]
	private Map<String, String> shapes;             // optional: terminal -> shape kind
}
