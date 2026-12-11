package org.springframework.samples.homepix.portfolio.keywords;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.core.style.ToStringCreator;
import org.springframework.samples.homepix.model.BaseEntity;
import org.springframework.samples.homepix.portfolio.collection.PictureFile;
import org.springframework.samples.homepix.portfolio.controllers.PaginationController;

import java.util.logging.Logger;

@Entity
@Getter
@Setter
@Table(name = "keyword_relationships_new")
public class KeywordRelationships {

	protected static final Logger logger = Logger.getLogger(PaginationController.class.getName());

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Integer id;

	public boolean isNew() {
		return this.id == null;
	}
	@ManyToOne
	@JoinColumn(name = "keyword_id")
	private Keyword keyword;

	@ManyToOne
	@JoinColumn(name = "entry_id")
	private PictureFile pictureFile;

	@Override
	public String toString() {
		return new ToStringCreator(this).append("id", this.getId()).toString();
	}

	public Integer getPictureId() {
		return (pictureFile != null) ? pictureFile.getId() : null;
	}
	public Keyword getKeyword() { return keyword; }

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}
}

