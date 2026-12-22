package org.springframework.samples.homepix.portfolio.collection;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.samples.homepix.CollectionRequestDTO;
import org.springframework.samples.homepix.portfolio.controllers.PaginationController;
import org.springframework.samples.homepix.portfolio.folder.Folder;
import org.springframework.samples.homepix.portfolio.folder.FolderRepository;
import org.springframework.samples.homepix.portfolio.folder.FolderService;
import org.springframework.samples.homepix.portfolio.maps.MapUtils;
import org.springframework.beans.factory.annotation.Autowired;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.springframework.samples.homepix.portfolio.keywords.KeywordRelationshipsRepository;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import org.springframework.transaction.annotation.Transactional;

// Service Layer
@Slf4j
@Service
public class PictureFileService {

	@Autowired
	protected PictureFileRepository pictureFileRepository;

	@Autowired
	protected FolderRepository folderRepository;

	@Autowired
	protected FolderService folderService;

	@Autowired
	private KeywordRelationshipsRepository keywordRelationshipRepository;

	private record SearchQuery(SearchMode mode, String term) {}
	private final Semaphore conversionSemaphore = new Semaphore(1);

	protected static final String bucketName = "picture-files";

	private enum SearchMode {
		NO_KEYWORDS {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {
				return repo.findByNoKeywordsAndDateRangeAndValidityAndAuthorization(
					first, last, isAdmin, userRoles, pageable);
			}
		},
		KEYWORD {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {
				return repo.findByWordInKeyword(term, first, last, isAdmin, userRoles, pageable);
			}
		},
		WHOLE_WORD {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {
				return repo.findByWholeWordInTitleOrFolderOrKeywordAndDateRangeAndValidityAndAuthorization(
					term, first, last, isAdmin, userRoles, pageable);
			}
		},
		REGEX_TITLE {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {

				try {
					Pattern.compile(term);
				} catch (PatternSyntaxException e) {
					throw new IllegalArgumentException("Invalid regex in search: " + e.getDescription(), e);
				}

				return repo.findByRegexInTitleAndDateRangeAndValidityAndAuthorization(
					term, first, last, isAdmin, userRoles, pageable);
			}
		},
		EXACT_TITLE {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {
				return repo.findByExactTitleAndDateRangeAndValidityAndAuthorization(
					term, first, last, isAdmin, userRoles, pageable);
			}
		},
		PLAIN {
			@Override
			Page<PictureFile> execute(PictureFileRepository repo, String term,
									  LocalDate first, LocalDateTime last,
									  boolean isAdmin, String userRoles, Pageable pageable) {
				return repo.findByWordInTitleOrFolderOrKeywordAndDateRangeAndValidityAndAuthorization(
					term, first, last, isAdmin, userRoles, pageable);
			}
		};

		abstract Page<PictureFile> execute(PictureFileRepository repo, String term,
										   LocalDate first, LocalDateTime last,
										   boolean isAdmin, String userRoles, Pageable pageable);
	}

	private static final Pattern KEYWORD = Pattern.compile("^:(.*)$");
	private static final Pattern WHOLE = Pattern.compile("^\"(.*)\"$");
	private static final Pattern EXACT = Pattern.compile("^'(.*)'$");
	private static final Pattern REGEX = Pattern.compile("^/(.*)/$");

	private static SearchQuery parse(String raw) {
		String text = raw == null ? "" : raw.trim();

		Matcher m;
		if ((m = KEYWORD.matcher(text)).matches()) {
			return ":!*".equals(text)
				? new SearchQuery(SearchMode.NO_KEYWORDS, null)
				: new SearchQuery(SearchMode.KEYWORD, m.group(1));
		}
		if ((m = REGEX.matcher(text)).matches()) {
			return new SearchQuery(SearchMode.REGEX_TITLE, m.group(1));
		}
		if ((m = WHOLE.matcher(text)).matches()) {
			return new SearchQuery(SearchMode.WHOLE_WORD, m.group(1));
		}
		if ((m = EXACT.matcher(text)).matches()) {
			return new SearchQuery(SearchMode.EXACT_TITLE, m.group(1));
		}
		return new SearchQuery(SearchMode.PLAIN, text);
	}

	public List<double[]> getNearbyPositions(double refLatitude, double refLongitude, int radius) {

		// Call the repository to find nearby pictures
		List<Object[]> results = pictureFileRepository.findPositionsWithinRadiusWithoutCrowding(refLatitude, refLongitude, radius);

		// Transform the result into a list of coordinates (latitude, longitude)
		List<double[]> nearbyCoordinates = new ArrayList<>();
		for (Object[] result : results) {
			double latitude = ((Number) result[1]).doubleValue();
			double longitude = ((Number) result[2]).doubleValue();
			nearbyCoordinates.add(new double[]{latitude, longitude});
		}

		return nearbyCoordinates;
	}

	public List<PictureFile> getNearbyPictures(double refLatitude, double refLongitude, int radius) {

		// Call the repository to find nearby pictures
		List<PictureFile> results = pictureFileRepository.findPicturesWithinRadiusWithoutCrowding(refLatitude, refLongitude, radius);

		return results;
	}

	public void addMapDetails(PictureFile file, Map<String, Object> model) {

		int radius = 1000;

		if (null != file.getLatitude() && null != file.getLongitude()) {

			// Get the reference image's latitude and longitude
			double refLatitude = file.getLatitude();
			double refLongitude = file.getLongitude();

			List<double[]> nearbyCoordinates = getNearbyPositions(refLatitude, refLongitude, radius);
			String key = System.getenv("GOOGLE_MAPS_KEY");
			String staticMapUrl = generateGoogleStaticMapWithMarkers(refLatitude, refLongitude, nearbyCoordinates, key);
			String liveMapUrl = generateGoogleMapsUrlWithMarkers(nearbyCoordinates, refLatitude, refLongitude);

			model.put("mapUrl", staticMapUrl);
			model.put("gpslink", liveMapUrl);
		}
	}

	public void addMapDetails(Iterable<PictureFile> files, Map<String, Object> model) {

		String key = System.getenv("GOOGLE_MAPS_KEY");
		Optional<String> staticMapUrl = generateGoogleStaticMapWithMarkers(files, key);
		Optional<String> liveMapUrl = generateGoogleMapsUrlWithMarkers(files);

		if (staticMapUrl.isPresent()) {

			model.put("mapUrl", staticMapUrl.get());
			model.put("gpslink", liveMapUrl);
		}
	}

	public String generateGoogleStaticMapWithMarkers(double refLatitude, double refLongitude, List<double[]> coordinates, String key) {

		// Base URL for the Static Map
		StringBuilder urlBuilder = new StringBuilder("https://maps.googleapis.com/maps/api/staticmap?");

		// Default parameters like zoom, size, etc.
		urlBuilder.append("size=300x300");

		int limit = 10;

		// Add markers for each set of coordinates
		for (double[] coord : coordinates) {

			double latitude = coord[0];
			double longitude = coord[1];
			if (latitude != refLatitude && longitude != refLongitude) {
				urlBuilder.append("&markers=color:yellow|").append(latitude).append(",").append(longitude);
			}

			if (--limit <= 0) {
				break;
			}
		}

		urlBuilder.append("&markers=scale:5|color:red|label:R|").append(refLatitude).append(",").append(refLongitude);

		// Append API key
		urlBuilder.append("&key=").append(key);

		return urlBuilder.toString();
	}

	public Optional<String> generateGoogleStaticMapWithMarkers(Iterable<PictureFile> files, String key) {

		// Base URL for the Static Map
		StringBuilder urlBuilder = new StringBuilder("https://maps.googleapis.com/maps/api/staticmap?");

		// Default parameters like zoom, size, etc.
		urlBuilder.append("size=300x200");

		int count = 0;

		// Add markers for each set of coordinates
		for (PictureFile pictureFile : files) {

			if (null != pictureFile.getLatitude() && null != pictureFile.getLongitude()) {

				urlBuilder.append("&markers=color:yellow|")
					.append(pictureFile.getLatitude())
					.append(",")
					.append(pictureFile.getLongitude());

				count++;

				if (count > 30) {
					break;
				}
			}
		}

		// Append API key
		urlBuilder.append("&key=").append(key);

		if (count > 0) {
			return Optional.ofNullable(urlBuilder.toString());
		}
		else {
			return Optional.ofNullable(null);
		}
	}

	public String generateGoogleMapsUrlWithMarkers(List<double[]> coordinates, double refLatitude, double refLongitude) {
		StringBuilder urlBuilder = new StringBuilder("https://www.google.com/maps/dir/");

		// Add the reference marker first with default text
		urlBuilder.append(refLatitude).append(",").append(refLongitude).append("/");

		// Add the rest of the nearby markers
		for (double[] coord : coordinates) {
			urlBuilder.append(coord[0]).append(",").append(coord[1]).append("/");
		}

		// Optionally add a default text for the reference marker (e.g., Picture by E.C. Bignell)
		urlBuilder.append("@").append(refLatitude).append(",").append(refLongitude)
			.append(",14z?hl=en");

		return urlBuilder.toString();
	}

	public Optional<String> generateGoogleMapsUrlWithMarkers(Iterable<PictureFile> files) {

		StringBuilder urlBuilder = new StringBuilder("https://www.google.com/maps/dir/");

		int count = 0;

		// Add the rest of the nearby markers
		for (PictureFile pictureFile : files) {

			if (null != pictureFile.getLatitude() && null != pictureFile.getLongitude()) {
				urlBuilder.append(pictureFile.getLatitude())
					.append(",")
					.append(pictureFile.getLongitude())
					.append("/");

				count++;
			}
		}

		// Optionally add a default text for the reference marker (e.g., Picture by E.C. Bignell)
		urlBuilder.append(",14z?hl=en");

		if (count > 0) {
			return Optional.ofNullable(urlBuilder.toString());
		}
		else {
			return Optional.ofNullable(null);
		}
	}

	public String loadMapPreview(Map<String, Object> model, String name) {

		Collection<Folder> folder = this.folderRepository.findByName(name);

		if (!folder.isEmpty()) {

			final String imagePath = System.getProperty("user.dir") + "/images/";

			List<PictureFile> content = pictureFileRepository.findByFolderName(name);

			if (!content.isEmpty()) {

				StringBuilder urlBuilder = new StringBuilder("https://www.google.com/maps/dir/");

				int limit = 10;

				// Add the rest of the nearby markers
				for (PictureFile pictureFile : content) {

					if (null != pictureFile.getLatitude() && null != pictureFile.getLongitude()) {
						urlBuilder.append(pictureFile.getLatitude())
							.append(",")
							.append(pictureFile.getLongitude())
							.append("/");

						if (--limit <= 0) {
							break;
						}
					}
				}

				List<List<Float>> nearbyCoordinates = content
					.stream()
					.filter(element -> element.getLatitude() != null && element.getLongitude() != null)
					.map(element -> Arrays.asList(element.getLatitude(), element.getLongitude()))
					.collect(Collectors.toList());
				List<PictureFile> nearbyPictures = content
					.stream()
					.filter(element -> element.getLatitude() != null && element.getLongitude() != null)
					.collect(Collectors.toList());

				if (!nearbyPictures.isEmpty()) {

					Map.Entry<MapUtils.LatLng, Integer> result = MapUtils.calculateCenterAndZoom(nearbyPictures);

					MapUtils.LatLng center = result.getKey();
					int zoom = result.getValue();

					model.put("zoom", zoom);
					model.put("refLatitude", nearbyPictures.iterator().next().getLatitude());
					model.put("refLongitude", nearbyPictures.iterator().next().getLongitude());
					model.put("picture", content.iterator().next());
					model.put("nearbyCoordinates", nearbyCoordinates);
					model.put("nearbyPictures", nearbyPictures);

					return "picture/pictureMap.html";			}
			}
		}

		return "redirect:/buckets/" + name;
	}

	public Page<PictureFile> getComplexSearchPageByLocation(String searchText,
												  LocalDate first,
												  LocalDateTime last,
												  boolean isAdmin,
												  String userRoles,
												  Pageable pageable
	) {
		return this.pictureFileRepository.findByLocationOnly(
			searchText,
			pageable
		);
	}

	@Cacheable(
		value = "complexSearchPage",
		key = "T(java.util.Objects).toString(#searchText, '') + '|' "
			+ "+ (#first != null ? #first.toString() : '') + '|' "
			+ "+ (#last != null ? #last.withNano(0).toString() : '') + '|' "
			+ "+ #isAdmin + '|' + #userRoles + '|' "
			+ "+ #pageable.pageNumber + '|' + #pageable.pageSize + '|' "
			+ "+ #pageable.sort.toString()"
	)
	@Transactional(readOnly = true)
	public Page<PictureFile> getComplexSearchPage(String searchText,
												  LocalDate first,
												  LocalDateTime last,
												  boolean isAdmin,
												  String userRoles,
												  Pageable pageable
	) {
		SearchQuery query = parse(searchText);

		Page<PictureFile> page = query.mode().execute(
			pictureFileRepository,
			query.term(),
			first, last, isAdmin, userRoles, pageable
		);
		loadFoldersFor(page.getContent());
		return page;
	}

	private void loadFoldersFor(List<PictureFile> pictures) {

		Set<Integer> folderIds = pictures.stream()
			.map(p -> p.getFolder().getId())  // need folderId on PictureFile, or use p.getFolder().getId() — but folder may be null in native query result
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		if (folderIds.isEmpty()) return;
		Map<Integer, Folder> folders = StreamSupport
			.stream(folderRepository.findAllById(folderIds).spliterator(), false)
			.collect(Collectors.toMap(Folder::getId, Function.identity()));
		for (PictureFile p : pictures) {
			if (p.getFolder().getId() != null) p.setFolder(folders.get(p.getFolder().getId()));
		}
	}

	public void applyArguments(Map<String, Object> model, CollectionRequestDTO requestDTO)
	{
		model.put("startDate", requestDTO.getFromDate());
		model.put("endDate", requestDTO.getToDate());
		model.put("sort", requestDTO.getSort());
		model.put("search", requestDTO.getSearch());

		String arguments = "";

		if (!requestDTO.getSearch().equals("")) {
			arguments += "search=" + requestDTO.getSearch();
		}
		if (arguments.length() > 0) {
			arguments = '?' + arguments + "#";
		}

		model.put("arguments", arguments);
	}

	@Cacheable("folderByName")
	public List<PictureFile> findByFolderName(String name) {
		return pictureFileRepository.findByFolderName(name);
	}

	@Cacheable("folderByNameAndParameters")
	public List<PictureFile> folderByNameAndParameters( String folder, String searchText, LocalDate startDate, LocalDate endDate ) {
		return pictureFileRepository.findByFolderName( folder, searchText, startDate, endDate );
	}

	// existing getExifEntries(...) and setDate(...) live here

	public void setDate(PictureFile picture, Map<String, String> properties) {

		final DateTimeFormatter formatter =
			new DateTimeFormatterBuilder()
				.appendPattern("yyyy:MM:dd HH:mm")
				.optionalStart()
				.appendPattern(":ss")
				.optionalEnd()
				.toFormatter(Locale.ENGLISH);

		try {

			String dateTimeString = properties.get("ProfileDateTime");

			if (null == dateTimeString || dateTimeString.equals("0000:00:00 00:00:00")) {
				dateTimeString = properties.get("DateTimeOriginal");
			}

			if (null != dateTimeString) {

				final String plus = "[+]";

				if (dateTimeString.contains("+")) {

					String[] parts = dateTimeString.split(plus);
					dateTimeString = parts[0];
				}

				final String minus = "[-]";

				if (dateTimeString.contains("+")) {

					String[] parts = dateTimeString.split(minus);
					dateTimeString = parts[0];
				}

				if (null != dateTimeString && !dateTimeString.equals("0000:00:00 00:00:00")) {

					LocalDateTime dateTime = null;

					try {
						// Strategy 1: Try parsing as-is
						dateTime = LocalDateTime.parse(dateTimeString, formatter);
					}
					catch (DateTimeParseException e) {
						// Strategy 2: Remove timezone offset (hyphen or plus followed by time)
						String cleaned = dateTimeString.replaceAll("[-+][0-9]{2}:[0-9]{2}$", "");

						try {
							dateTime = LocalDateTime.parse(cleaned, formatter);
						}
						catch (DateTimeParseException e2) {
							// Strategy 3: Try a more aggressive cleanup - remove anything after space
							String[] parts = dateTimeString.split("\\s+");
							if (parts.length >= 2) {
								cleaned = parts[0] + " " + parts[1].replaceAll("[-+].*$", "");
								try {
									dateTime = LocalDateTime.parse(cleaned, formatter);
								}
								catch (DateTimeParseException e3) {
									System.err.println("All parsing strategies failed for: " + dateTimeString);
									throw e3; // Re-throw if you want to handle it higher up
								}
							}
						}
					}

					if (dateTime != null) {
						picture.setTaken_on(dateTime);
					}
				}
			}
		}
		catch (Exception ex) {

			// TODO: Duplicate date code
			System.out.println(ex);
			ex.printStackTrace();

			final String format = "yyyy:MM:dd HH:mm:ss";

			Supplier<String> today = () -> {
				DateTimeFormatter dtf = DateTimeFormatter.ofPattern(format);
				LocalDateTime now = LocalDateTime.now();
				return dtf.format(now);
			};
			LocalDateTime dateTime = LocalDateTime.parse(today.get(), formatter);

			picture.setTaken_on(dateTime);
		}
	}

	@Transactional
	public DateUpdateResultDto updateDates(PaginationController controller,List<PictureInfoDto> pictureIds) throws IOException {

		int totalIdsProvided = pictureIds.size();
		List<String> updatedIds = new ArrayList<>();
		List<String> skippedIds = new ArrayList<>();
		List<String> notFoundIds = new ArrayList<>();

		for (PictureInfoDto dto : pictureIds) {

			Integer id = dto.getId();

			Optional<PictureFile> optPicture = pictureFileRepository.findById(id);

			if (optPicture.isEmpty()) {
				notFoundIds.add(id.toString());
				continue;
			}

			PictureFile picture = optPicture.get();

			if (!needsDateUpdate(picture)) {
				skippedIds.add(id.toString());
				continue;
			}

			LocalDateTime dateTaken = dto.getTaken_on();

			if (dateTaken == null
				|| "0000:00:00 000:00:00".equals(dateTaken)
				|| "1970-01-01T00:00".equals(dateTaken)) {

				skippedIds.add(id.toString());
				continue;
			}

			picture.setTaken_on(dateTaken);

			pictureFileRepository.save(picture);

			updatedIds.add(id.toString());
		}

		int picturesFound = totalIdsProvided - notFoundIds.size();
		int updatedCount = updatedIds.size();
		int skippedCount = skippedIds.size();

		return new DateUpdateResultDto(
			totalIdsProvided,
			picturesFound,
			updatedCount,
			skippedCount,
			updatedIds,
			skippedIds,
			notFoundIds
		);
	}

	@Transactional
	public DateUpdateResultDto updateDatesFromExif(PaginationController controller,List<PictureInfoDto> pictureIds) throws IOException {

		int totalIdsProvided = pictureIds.size();
		List<String> updatedIds = new ArrayList<>();
		List<String> skippedIds = new ArrayList<>();
		List<String> notFoundIds = new ArrayList<>();

		for (PictureInfoDto dto : pictureIds) {

			Integer id = dto.getId();

			Optional<PictureFile> optPicture = pictureFileRepository.findById(id);

			if (optPicture.isEmpty()) {
				notFoundIds.add(id.toString());
				continue;
			}

			PictureFile picture = optPicture.get();

			if (!needsDateUpdate(picture)) {
				skippedIds.add(id.toString());
				continue;
			}

			// Get EXIF key / name from the picture
			String exifName = getExifNameForPicture(picture);

			Map<String, String> properties = controller.getExifEntries(exifName);

			// This function already exists per your description
			setDate(picture, properties);

			pictureFileRepository.save(picture);

			updatedIds.add(id.toString());
		}

		int picturesFound = totalIdsProvided - notFoundIds.size();
		int updatedCount = updatedIds.size();
		int skippedCount = skippedIds.size();

		return new DateUpdateResultDto(
			totalIdsProvided,
			picturesFound,
			updatedCount,
			skippedCount,
			updatedIds,
			skippedIds,
			notFoundIds
		);
	}

	/**
	 * Decide whether the picture needs its date updated.
	 * Adjust this if dateTaken is not a String in your model.
	 */
	private boolean needsDateUpdate(PictureFile picture) {

		String dateTaken = picture.getTaken_on().toString(); // adjust getter as needed

		return dateTaken == null
			|| "0000:00:00 000:00:00".equals(dateTaken)
			|| "1970-01-01T00:00".equals(dateTaken);
	}

	/**
	 * How to derive the EXIF object key from a PictureFile.
	 * Adapt this to your actual model (s3Key, path, etc.).
	 */
	private String getExifNameForPicture(PictureFile picture) {
		// Example – change to match your entity fields:
		return picture.getFolderName();
		// or picture.getS3Key() + ".exif.xml"
		// or whatever you already use when calling getExifEntries(...)
	}

	@Cacheable(value = "getCompressedImage1600pxAsBytes", key = "#directory + '/' + #file", unless = "#result == null")
	public byte[] getCachedCompressed1600pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 1600);
	}

	@Cacheable(value = "getCompressedImage800pxAsBytes", key = "#directory + '/' + #file", unless = "#result == null")
	public byte[] getCachedCompressed800pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 800);
	}

	@Cacheable(value = "getCompressedImage400pxAsBytes", key = "#directory + '/' + #file", unless = "#result == null")
	public byte[] getCachedCompressed400pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 400);
	}

	@Cacheable(value = "getCompressedImage200pxAsBytes", key = "#directory + '/' + #file", unless = "#result == null")
	public byte[] getCachedCompressed200pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 200);
	}

	public byte[] getCompressed1600pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 1600);
	}

	public byte[] getCompressed800pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 800);
	}

	public byte[] getCompressed400pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 400);
	}

	public byte[] getCompressed200pxBytes(String directory, String file) throws IOException, InterruptedException {
		return getSmallCompressedFileFromBucket(directory, file, 200);
	}

	/**
	 * Returns the compressed webp bytes. Does NOT write to any response.
	 * Throws NoSuchKeyException if source is missing, returns null if generation fails.
	 */
	public byte[] getSmallCompressedFileFromBucket(String directory, String file, Integer size)
		throws IOException, InterruptedException {

		String compressedPath = directory + "/" + size + "px/" + file + "_" + size + "px";
		boolean portrait = size != 200;
		String key = "jpegs/" + compressedPath + ".webp";

		if (folderService.objectExists(key)) {
			try (InputStream s3Stream = folderService.downloadFileStream(key)) {
				return s3Stream.readAllBytes();   // ← bytes, not response
			}
		}

		// Generate image
		log.info("Compressed file missing; creating " + directory + '/' + file + "_" + size + "px");
		byte[] compressedImage = generateAndSaveCompressedImage(directory, file, size, portrait, compressedPath);
		return compressedImage; // may be null on failure
	}

	private byte[] generateAndSaveCompressedImage(String directory, String file, int height, boolean portrait, String compressedPath) throws InterruptedException {

		// Use semaphore to limit concurrent conversions
		if (!conversionSemaphore.tryAcquire(30, TimeUnit.SECONDS)) {
			log.warn("Conversion queue full, skipping: " + directory + '/' + file);
			return null;
		}

		try {
			// Stream original image directly from S3 - NO byte array loading!
			try (InputStream imageStream = folderService.downloadFileStream("jpegs/" + directory + "/" + file + ".jpg")) {

				// Convert using streaming - passes the InputStream directly
				byte[] compressedBytes = convertToSmallWebPFixedHeightStreaming(height, portrait, imageStream, 1f);

				if (compressedBytes == null) {
					return null;
				}

				// Save to S3 asynchronously
				CompletableFuture.runAsync(() -> {
					try {
						PutObjectRequest putObjectRequest = PutObjectRequest.builder()
							.bucket(bucketName)
							.key("jpegs/" + compressedPath + ".webp")
							.build();

						folderService.getS3Client().putObject(putObjectRequest,
							software.amazon.awssdk.core.sync.RequestBody.fromBytes(compressedBytes));
						log.debug("Cached thumbnail: " + compressedPath);
					} catch (Exception e) {
						log.warn("Failed to cache compressed image: " + compressedPath, e);
					}
				});

				return compressedBytes;
			}

		} catch (NoSuchKeyException e) {
			log.info("Source image not found: " + directory + '/' + file);
			return null;
		} catch (OutOfMemoryError e) {
			log.error("OOM during conversion: " + directory + '/' + file);
			System.gc(); // Attempt cleanup
			return null;
		} catch (Exception e) {
			log.error("Error generating thumbnail: " + directory + '/' + file, e);
			return null;
		} finally {
			conversionSemaphore.release();
		}
	}

	private byte[] convertToSmallWebPFixedHeightStreaming(int height, boolean portrait, InputStream imageStream, float quality) throws Exception {

		// Use ImageIO with streaming to avoid loading full image twice
		try (ImageInputStream iis = ImageIO.createImageInputStream(imageStream)) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
			if (!readers.hasNext()) {
				throw new IOException("No image reader found");
			}

			ImageReader reader = readers.next();
			reader.setInput(iis);

			// Get dimensions without loading full image
			int originalWidth = reader.getWidth(0);
			int originalHeight = reader.getHeight(0);

			// Calculate target dimensions
			int targetHeight;
			int targetWidth;

			if (portrait) {
				targetWidth = height;
				targetHeight = (int) ((double) originalHeight / originalWidth * targetWidth);
			} else {
				targetHeight = height;
				targetWidth = (int) ((double) originalWidth / originalHeight * targetHeight);
			}

			// If image is already small enough, we can't return original here
			// because we don't have the original bytes. Just process it anyway.
			// (Small images won't cause OOM)

			// Read only what we need with subsampling for large images
			ImageReadParam param = reader.getDefaultReadParam();
			if (originalWidth > 3000 || originalHeight > 3000) {
				int subsampling = Math.max(2, originalWidth / 2000);
				param.setSourceSubsampling(subsampling, subsampling, 0, 0);
			}

			BufferedImage original = reader.read(0, param);

			// Scale down
			BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
			Graphics2D g2d = scaled.createGraphics();
			g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2d.drawImage(original, 0, 0, targetWidth, targetHeight, null);
			g2d.dispose();

			// Convert to WebP using streaming
			ByteArrayOutputStream webpOutputStream = new ByteArrayOutputStream();

			// Use Java's built-in WebP writer if available, otherwise use cwebp
			if (hasWebPWriter()) {
				ImageWriter writer = ImageIO.getImageWritersByMIMEType("image/webp").next();
				writer.setOutput(ImageIO.createImageOutputStream(webpOutputStream));
				writer.write(scaled);
			} else {
				// Fall back to cwebp process
				webpOutputStream.write(convertToWebPWithProcess(scaled, quality));
			}

			return webpOutputStream.toByteArray();
		}
	}

	private boolean hasWebPWriter() {
		return ImageIO.getImageWritersByMIMEType("image/webp").hasNext();
	}

	private byte[] convertToWebPWithProcess(BufferedImage image, float quality) throws Exception {
		// Write to temp JPEG with streaming
		File tempJpeg = File.createTempFile("resized", ".jpg");
		try {
			ImageIO.write(image, "jpg", tempJpeg);

			// Convert to WebP
			File tempWebP = File.createTempFile("output", ".webp");
			try {
				ProcessBuilder pb = new ProcessBuilder(
					"cwebp", "-q", String.valueOf((int)(quality * 100)),
					tempJpeg.getAbsolutePath(), "-o", tempWebP.getAbsolutePath()
				);
				pb.environment().put("PATH", "/usr/local/bin:/usr/bin:/bin");
				pb.redirectErrorStream(true);
				Process process = pb.start();
				int exitCode = process.waitFor();

				if (exitCode != 0) {
					throw new IOException("cwebp failed with exit code: " + exitCode);
				}

				// Read result
				byte[] result = Files.readAllBytes(tempWebP.toPath());
				return result;

			} finally {
				tempWebP.delete();
			}
		} finally {
			tempJpeg.delete();
		}
	}
}
