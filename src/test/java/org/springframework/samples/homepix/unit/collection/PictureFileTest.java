package org.springframework.samples.homepix.unit.collection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.samples.homepix.portfolio.collection.PictureFile;
import org.springframework.samples.homepix.portfolio.folder.Folder;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@DataJpaTest
class PictureFileTest {

	@Autowired
	TestEntityManager em;

	@Test
	void folderNull_fallsBackToFilename() {
		PictureFile pf = new PictureFile();
		pf.setFilename("/Stuff/dsc_1234.jpg");
		pf.setFolder(null);
		assertThat(pf.getMediumFilename()).isEqualTo("/web-images/Stuff/200px/dsc_1234_200px.webp");
		assertThat(pf.getLargeFilename()).contains("/web-images/Stuff/1600px/");
		assertThat(pf.getFolderName()).isEqualTo("Stuff");
	}

	@Test
	void folderUninitializedProxy_fallsBackToFilename() {

		// persist a PictureFile with a Folder, flush, then clear the persistence context
		Folder f = new Folder(); f.setName("Stuff");
		em.persist(f);
		PictureFile pf = new PictureFile();
		pf.setFilename("/Stuff/dsc_1234.jpg");
		pf.setFolder(f);
		pf.setTitle("Test Folder");
		em.persist(pf);
		em.flush();
		em.clear();  // now pf.folder is an uninitialized proxy

		PictureFile reloaded = em.find(PictureFile.class, pf.getId());
		assertThat(reloaded.getMediumFilename()).contains("/web-images/Stuff/");
	}

	@Test
	void folderReal_usesFolderName() {
		PictureFile pf = new PictureFile();
		pf.setFilename("/Stuff/dsc_1234.jpg");
		Folder f = new Folder();
		f.setName("RenamedFolder");
		pf.setFolder(f);
		assertThat(pf.getFolderName()).isEqualTo("RenamedFolder");
		assertThat(pf.getMediumFilename()).contains("/web-images/RenamedFolder/200px/");
	}
}
