package org.springframework.samples.homepix.unit.collection;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.samples.homepix.DateParsingService;
import org.springframework.samples.homepix.portfolio.album.AlbumContentRepository;
import org.springframework.samples.homepix.portfolio.album.AlbumRepository;
import org.springframework.samples.homepix.portfolio.album.AlbumService;
import org.springframework.samples.homepix.portfolio.collection.*;
import org.springframework.samples.homepix.portfolio.folder.Folder;
import org.springframework.samples.homepix.portfolio.folder.FolderRepository;
import org.springframework.samples.homepix.portfolio.folder.FolderService;
import org.springframework.samples.homepix.portfolio.keywords.KeywordRelationshipsRepository;
import org.springframework.samples.homepix.portfolio.keywords.KeywordRelationshipsService;
import org.springframework.samples.homepix.portfolio.keywords.KeywordRepository;
import org.springframework.samples.homepix.portfolio.keywords.KeywordService;
import org.springframework.samples.homepix.portfolio.locations.LocationRelationshipsRepository;
import org.springframework.samples.homepix.portfolio.locations.LocationService;
import org.springframework.samples.homepix.sales.ArchiveService;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.prefs.Preferences;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import org.mockito.MockedStatic;
import static org.mockito.Mockito.mockStatic;

@SpringBootTest
@AutoConfigureMockMvc
class PictureCollectionControllerTest {

	@Autowired MockMvc mvc;
	@MockBean
	PictureFileService pictureFileService;
	@MockBean
	AlbumService albumService;
	@MockBean
	FolderService folderService;
	@MockBean
	LocationService locationService;
	@MockBean
	KeywordService keywordService;
	@MockBean
	KeywordRelationshipsService keywordRelationshipsService;
	@MockBean
	ArchiveService archiveService;
	@MockBean
	DateParsingService dateParsingService;
	@MockBean
	PictureService pictureService;
	@MockBean
	PictureElasticSearchService pictureElasticSearchService;
	@MockBean
	PictureCollectionRepository pictures;
	@MockBean
	PictureFileRepository pictureFiles;
	@MockBean
	AlbumRepository albums;
	@MockBean
	AlbumContentRepository albumContent;
	@MockBean
	KeywordRepository keyword;
	@MockBean
	KeywordRelationshipsRepository keywordsRelationships;
	@MockBean
	FolderRepository folders;
	@MockBean
	LocationRelationshipsRepository locationRelationships;

	@Test
	void showFilteredCollection_renders_withRealFolder() throws Exception {
		Folder f = new Folder();
		f.setName("Stuff");
		PictureFile pf = new PictureFile();
		pf.setFilename("/Stuff/dsc_1234.jpg");
		pf.setTitle("Test");
		pf.setFolder(f);

		when(pictureFileService.getComplexSearchPage(any(), any(), any(), anyBoolean(), any(), any()))
			.thenReturn(new PageImpl<>(List.of(pf)));

		mvc.perform(get("/collection/1")
				.param("fromDate", "")
				.param("toDate", ""))
			.andExpect(status().isOk());
	}

	@Test
	void showFilteredCollection_renders_withUninitializedFolderProxy() throws Exception {
		Folder proxy = mock(Folder.class);

		try (MockedStatic<Hibernate> hibernate = mockStatic(Hibernate.class)) {
			hibernate.when(() -> Hibernate.isInitialized(proxy)).thenReturn(false);
			// also make the fallback not blow up if your code calls Hibernate methods elsewhere:
			// hibernate.when(() -> Hibernate.isInitialized(any())).thenReturn(false);

			PictureFile pf = new PictureFile();
			pf.setFilename("/Stuff/dsc_1234.jpg");
			pf.setTitle("Test");
			pf.setFolder(proxy);

			when(pictureFileService.getComplexSearchPage(any(), any(), any(), anyBoolean(), any(), any()))
				.thenReturn(new PageImpl<>(List.of(pf)));

			mvc.perform(get("/collection/1")
					.param("fromDate", "")
					.param("toDate", ""))
				.andExpect(status().isOk());
		}
	}

	@Test
	void showFilteredCollection_renders_withNullFolder() throws Exception {
		PictureFile pf = new PictureFile();
		pf.setFilename("/Stuff/dsc_1234.jpg");
		pf.setTitle("Test");
		// folder left null

		when(pictureFileService.getComplexSearchPage(any(), any(), any(), anyBoolean(), any(), any()))
			.thenReturn(new PageImpl<>(List.of(pf)));

		mvc.perform(get("/collection/1")
				.param("fromDate", "")
				.param("toDate", ""))
			.andExpect(status().isOk());
	}
}
