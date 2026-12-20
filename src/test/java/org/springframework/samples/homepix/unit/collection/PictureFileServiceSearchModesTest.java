package org.springframework.samples.homepix.unit.collection;


import jakarta.transaction.Transactional;
import org.checkerframework.checker.units.qual.A;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.samples.homepix.portfolio.collection.PictureFile;
import org.springframework.samples.homepix.portfolio.collection.PictureFileRepository;
import org.springframework.samples.homepix.portfolio.collection.PictureFileService;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@SpringBootTest
@Transactional
class PictureFileServiceSearchModesTest {

	@Autowired
	PictureFileService service;
	@Autowired
	PictureFileRepository repo;
	@Autowired
	PictureFileService pictureFileService;

	@Test
	void searchByWord_executesNativeQueryWithoutError() {
		// whatever input triggers SearchMode$6 — non-empty searchText
		Page<PictureFile> page = service.getComplexSearchPage(
			"chiesa", LocalDate.of(1970, 1, 1),
			LocalDateTime.now(), false, "ROLE_USER",
			PageRequest.of(0, 10));
		assertThat(page).isNotNull();   // the assertion that matters: it didn't throw
		assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(0);
	}

	@Test
	void search_returnsPicturesWithInitializedFolders() {
		Page<PictureFile> page = this.pictureFileService.getComplexSearchPage(
			"bridge",
			LocalDate.of(1970, 01, 01),
			LocalDateTime.of(2026, 01, 01, 1, 1, 1),
			false,
			"ROLE_USER",
			PageRequest.of(1, 20, Sort.by("filename")
		)
		);
		for (PictureFile p : page.getContent()) {
			assertThat(p.getFolder()).isNotNull();
			assertThat(Hibernate.isInitialized(p.getFolder())).isTrue();
		}
	}
}



