package org.springframework.samples.homepix.portfolio.keywords;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.samples.homepix.portfolio.collection.PictureFile;
import org.springframework.samples.homepix.portfolio.collection.PictureFileRepository;
import org.springframework.samples.homepix.portfolio.collection.PictureFileValidator;
import org.springframework.samples.homepix.portfolio.collection.PictureRangeService;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@RestController
@RequestMapping("/api/keywords")
@Secured("ROLE_ADMIN")
public class KeywordRestController {

	@Autowired
	private KeywordService keywordService;

	@Autowired
	private PictureFileRepository pictureFileRepository;

	@Autowired
	private KeywordRepository keywordRepository;

	@Autowired
	private KeywordRelationshipsRepository keywordRelationshipsRepository;

	@Autowired
	PictureRangeService pictureRangeService;

	// Get all pictures and return as JSON
	@GetMapping("/")
	public List<Keyword> getAllKeywords() {
		return keywordService.findAll();
	}

	// General method to update any fields based on JSON structure
	@PostMapping("/update")
	public ResponseEntity<String> updateKeywords(@RequestBody List<Map<String, Object>> updates) {
		try {
			keywordService.updateKeywords(updates);
			return ResponseEntity.ok("Records updated successfully");
		} catch (Exception e) {
			return ResponseEntity.badRequest().body("Error updating records: " + e.getMessage());
		}
	}

	@GetMapping("/get/{id}")
	@ResponseBody
	public ResponseEntity<String> getKeywords(@PathVariable("id") Integer id) {

		List<String> list = new ArrayList<>();

		Optional<PictureFile> pictureFile = pictureFileRepository.findById(id);

		if (pictureFile.isPresent()) {

			PictureFile picture = pictureFile.get();

			return ResponseEntity.ok(keywordRelationshipsRepository.findByPictureId(id).stream()
				.map(relationship -> relationship.getKeyword().getWord())
				.distinct()
				.sorted()
				.collect(Collectors.joining(",")));
		}

		return ResponseEntity.ok("");
	}

	@PostMapping("/add/{id}")
	@ResponseBody
	public ResponseEntity<List<String>> addKeywords(@RequestBody Map<String, Object> updates, @PathVariable("id") Integer id) {

		String vocabulary = (String) updates.get("vocabulary");
		String[] words = vocabulary.split(",");

		List<Integer> ids = new ArrayList<>();
		ids.add(id);

		List<PictureFile> files = pictureFileRepository.findAllById(ids);

		for (PictureFile pictureFile : files) {
			for (String word : words) {
				if (!word.strip().isEmpty()) {
					keywordService.addKeywordToPicture(pictureFile, word.strip().toLowerCase());
				}
			}
		}

		List<String> list = keywordRelationshipsRepository.findByPictureId(ids.iterator().next()).stream()
			.map(KeywordRelationships::getKeyword)
			.map(Keyword::getWord)
			.sorted()
			.collect(Collectors.toList());

		return ResponseEntity.ok(list);
	}

	@PostMapping("/batch/add/{ids}")
	@ResponseBody
	public ResponseEntity<List<String>> addKeywords(@RequestBody Map<String, Object> updates, @PathVariable("ids") String idstrings) {

		String vocabulary = (String) updates.get("vocabulary");
		String[] tags = vocabulary.split(",");
		List<String> list = new ArrayList<>();

		if (tags.length > 0) {

			String[] words = idstrings.split(",");

			if (words.length > 0) {

				List<Integer> ids = Arrays.stream(words)
					.map(Integer::valueOf)
					.toList();

				List<PictureFile> files = pictureFileRepository.findAllById(ids);

				for (PictureFile file : files) {

					for (String word : tags) {
						keywordService.addKeywordToPicture(file, word.strip().toLowerCase());
					}
				}
			}
		}

		String[] id_numbers = idstrings.split(",");
		List<Integer> numbers = Arrays.stream(id_numbers)
			.map(Integer::valueOf)
			.toList();

		list = keywordRelationshipsRepository.findByPictureId(numbers.iterator().next()).stream()
			.map(KeywordRelationships::getKeyword)
			.map(Keyword::getWord)
			.sorted()
			.collect(Collectors.toList());

		return ResponseEntity.ok(list);
	}

	@PostMapping("/remove/{ids}")
	@ResponseBody
	public ResponseEntity<List<String>> removeKeywords(@RequestBody Map<String, Object> updates, @PathVariable("ids") String ids) {

		String vocabulary = (String)updates.get("vocabulary");
		String[] words = vocabulary.split(",");

		List<String> list = new ArrayList<>();

		if (words.length > 0) {

			String[] id_numbers = ids.split(",");
			List<Integer> numbers = Arrays.stream(id_numbers)
				.map(Integer::valueOf)
				.toList();

			List<PictureFile> files = pictureFileRepository.findAllById(numbers);

			for (PictureFile pictureFile : files) {
				for (String word : words) {
					keywordService.removeKeywordFromPicture(pictureFile, word);
				}
			}

			list = keywordRelationshipsRepository.findByPictureId(numbers.iterator().next()).stream()
				.map(KeywordRelationships::getKeyword)
				.map(Keyword::getWord)
				.sorted()
				.collect(Collectors.toList());

			return ResponseEntity.ok(list);
		}

		return ResponseEntity.ok(list);
	}

	@PostMapping("/batch/remove/{ids}")
	@ResponseBody
	public ResponseEntity<List<String>> batchRemoveKeywords(@RequestBody Map<String, Object> updates, @PathVariable("ids") String ids) {

		final Pattern series = Pattern.compile("[0-9]+-[0-9]+");

		String vocabulary = (String) updates.get("vocabulary");
		String[] words = vocabulary.split(",");

		String sStart = ids;
		String sEnd = ids;

		Matcher hideMatcher = series.matcher(ids);

		if (hideMatcher.find()) {

			String[] idArray = ids.split("-");

			sStart = idArray[0];
			sEnd = idArray[1];
		}

		Long start = Long.parseLong(sStart);
		Long end = Long.parseLong(sEnd);

		List<String> response = new ArrayList<>();

		List<PictureFile> pictureFiles = pictureFileRepository.findAllWithNoKeywordsInIdRange(start, end);

		for (long id = start; id <= end; id++) {

			Optional<PictureFile> pictureFile = pictureFileRepository.findById((int) id);

			if (pictureFile.isPresent()) {

				List<Integer> idList = new ArrayList<>();
				idList.add((int)id);

				List<PictureFile> files = pictureFileRepository.findAllById(idList);

				for (PictureFile file : files) {
					for (String word : words) {
						keywordService.removeKeywordFromPicture(file, word);
					}
				}

				List<String> list = keywordRelationshipsRepository.findByPictureId(idList.iterator().next()).stream()
					.map(KeywordRelationships::getKeyword)
					.map(Keyword::getWord)
					.sorted()
					.collect(Collectors.toList());

				response.addAll(list);
			}
		}

		return ResponseEntity.ok(response);
	}
}
