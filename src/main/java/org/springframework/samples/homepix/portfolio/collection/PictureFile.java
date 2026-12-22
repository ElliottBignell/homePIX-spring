/*
 * Copyright 2012-2019 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.homepix.portfolio.collection;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.samples.homepix.model.BaseEntity;
import org.springframework.samples.homepix.portfolio.album.AlbumContent;
import org.springframework.samples.homepix.portfolio.categories.Category;
import org.springframework.samples.homepix.portfolio.folder.Folder;
import org.springframework.samples.homepix.portfolio.locations.Location;

/**
 * Simple business object representing a pet.
 *
 * @author Ken Krebs
 * @author Juergen Hoeller
 * @author Sam Brannen
 */
@Getter
@Setter
@Entity
@Table(name = "picture_file")
public class PictureFile extends BaseEntity {

	@Column(name = "filename", unique = true)
	@NotEmpty
	private String filename;

	@Column(name = "title")
	@NotEmpty
	private String title;

	@Column(name = "last_modified")
	@DateTimeFormat(pattern = "yyyy-MM-dd")
	private LocalDate last_modified;

	@ManyToOne
	@JoinColumn(name = "path_id")
	private PictureFileType path;

	@ManyToOne
	@JoinColumn(name = "folder")
	private Folder folder;

	@Column(name = "width")
	private Integer width;

	@Column(name = "height")
	private Integer height;

	@Column(name = "sortkey")
	private Integer sortkey;

	@Column(name = "added_on")
	@DateTimeFormat(pattern = "yyyy-MM-dd")
	private LocalDate added_on;

	@Column(name = "taken_on")
	@DateTimeFormat(pattern = "yyyy-MM-dd")
	private LocalDateTime taken_on;

	@ManyToOne
	@JoinColumn(name = "primary_category")
	private Category primaryCategory;

	@ManyToOne
	@JoinColumn(name = "secondary_category")
	private Category secondaryCategory;

	@Column(name = "hits")
	private int hits;

	@Column(name = "CameraModel")
	private String cameraModel;

	@Column(name = "ExposureTime")
	private String exposureTime;

	@Column(name = "FNumber")
	private String fNumber;

	@Column(name = "ExposureProgram")
	private String exposureProgram;

	@Column(name = "MeteringMode")
	private String meteringMode;

	@Column(name = "LightSource")
	private String lightSource;

	@Column(name = "FocalLength")
	private String focalLength;

	@Column(name = "Roles")
	private String roles;

	@Column(name = "gps")
	private String gps;

	@Column(name = "latitude", nullable = true, updatable = true)
	private Float latitude;

	@Column(name = "longitude", nullable = true, updatable = true)
	private Float longitude;

	@JsonIgnore // This will exclude the field from JSON serialization
	@OneToMany(mappedBy = "pictureFile")
	private List<AlbumContent> albumContent;

	@Column(name = "aspect_ratio")
	private Float aspect_ratio;

	public String getGpslink() {
		return String.format("https://maps.google.com/?q=%f,%f", latitude, longitude);
	}

	public String getGPSThumbnail() {

		String key = System.getenv("GOOGLE_MAPS_KEY"); // Accessing environment variable

		return String.format("https://maps.googleapis.com/maps/api/staticmap?center=%f,%f&zoom=14&size=300x300&markers=color:red|%f,%f&key=%s",
			latitude, longitude, latitude, longitude, key);
	}

	public String fileNameOnly() {

		File f = new File(this.filename);
		return f.getName();
	}

	public String _getCompressedFilename() {

		String filename = getLargeFilename()
			.replace(".jpg", "_200px.webp");
		return filename;
	}

	public String getCompressedFilename() {

		try {

			String[] parts = this.filename.replace("jpg", "webp").split("/");
			String filename = parts[parts.length - 1];
			String[] bodyAndExtension = filename.split("[\\.]");

			int length = bodyAndExtension.length;

			if (length > 1) {

				bodyAndExtension[length - 2] = bodyAndExtension[length - 2] + "_max";

				filename = String.join(".", bodyAndExtension);

				if (null != this.folder) {
					return "/web-images/" + this.folder.getName() + "/200px/" + filename;
				}
				else {

					int slashIndex = this.filename.indexOf('/', 1);

					if (slashIndex > 1) {

						String folderName = this.filename.substring(1, slashIndex);

						return "/web-images/" + folderName + "/200px/" + filename;
					}
				}
			}
		}
		catch (Exception e) {
			logger.log(Level.SEVERE, "An error occurred: " + e.getMessage(), e);
		}

		return this.filename;
	}

	public String getMediumFilename() {
		return getSizedFilename(200, false);
	}

	public String getCachedMediumFilename() {
		logger.info( getSizedFilename(200, false).replace("web-images", "cached"));
		return getSizedFilename(200, false).replace("web-images", "cached");
	}

	public String getMediumFilename200() {
		return getSizedFilename(200, true);
	}

	public String getMediumFilename400() {
		return getSizedFilename(400, true);
	}

	public String getMediumFilename800() {
		return getSizedFilename(800, true);
	}

	public String getMediumFilename1600() {
		return getSizedFilename(1600, true);
	}

	public String getCachedMediumFilename1600() {
		return getSizedFilename(1600, false).replace("web-images", "cached");
	}

	public String getSizedFilename(int size, boolean portrait) {

		try {

			String[] parts = this.filename.replace(".jpg", ".webp").split("/");
			String filename = parts[parts.length - 1];
			String[] bodyAndExtension = filename.split("[\\.]");
			String pixels = "px";
			String suffix = pixels + (portrait ? "_y" : "");

			int length = bodyAndExtension.length;

			if (length > 1) {

				bodyAndExtension[length - 2] = bodyAndExtension[length - 2] + "_" + String.valueOf(size) + suffix;

				filename = String.join(".", bodyAndExtension);

				if (null != this.folder) {
					return "/web-images/" + this.folder.getName() + "/" + String.valueOf(size) + pixels + "/" + filename;
				}
				else {

					int slashIndex = this.filename.indexOf('/', 1);

					if (slashIndex > 1) {

						String folderName = (this.folder != null) ? this.folder.getName() : this.filename.substring(1, this.filename.indexOf('/', 1));

						return "/web-images/" + folderName + "/" + String.valueOf(size) + pixels + "/" + filename;
					}
				}
			}
		}
		catch (Exception e) {
			logger.log(Level.SEVERE, "An error occurred: " + e.getMessage(), e);
		}

		return this.filename;
	}

	public String getLargeFilename() {

		try {
			String[] parts = this.filename.split("/");
			String filename = parts[parts.length - 1];
			String folderName = (this.folder != null) ? this.folder.getName() : this.filename.substring(1, this.filename.indexOf('/', 1));
			//return ("/web-images/" + folderName + "/1600px/" + filename).replace(".jpg", "_1600px_y.webp");
			return ("/web-images/" + folderName + "/" + filename).replace(".jpg", ".webp");
		} catch (Exception e) {
			logger.log(Level.SEVERE, "An error occurred: " + e.getMessage(), e);
			return this.filename;
		}
	}

	public String getCachedLargeFilename() {

		try {
			String[] parts = this.filename.split("/");
			String filename = parts[parts.length - 1];
			String folderName = (this.folder != null) ? this.folder.getName() : this.filename.substring(1, this.filename.indexOf('/', 1));
			//return ("/web-images/" + folderName + "/1600px/" + filename).replace(".jpg", "_1600px_y.webp");
			return ("/cached/" + folderName + "/" + filename).replace(".jpg", ".webp");
		} catch (Exception e) {
			logger.log(Level.SEVERE, "An error occurred: " + e.getMessage(), e);
			return this.filename;
		}
	}

	public String getDisplayFilename() {

		try {
			return (this.folder != null) ? this.folder.getName() + "/" + filename : this.filename.substring(1, this.filename.indexOf('/', 1));
		}
		catch (Exception e) {
			logger.log(Level.SEVERE, "An error occurred: " + e.getMessage(), e);
		}

		return "";
	}

	public String getFolderName() {
		return resolveFolderName();
	}

	private String resolveFolderName() {
		try {
			if (this.folder != null && org.hibernate.Hibernate.isInitialized(this.folder)) {
				return this.folder.getName();
			}
		} catch (Exception ignored) {
			// fall through to filename parsing
		}
		int slashIndex = this.filename.indexOf('/', 1);
		if (slashIndex > 1) {
			return this.filename.substring(1, slashIndex);
		}
		return "";
	}

	public Integer getDisplayWidth() {

		if (null == width || null == height) {
			return 300;
		}

		float aspectRratio = (float) width / (float) height;
		return (int) (200.0 * aspectRratio);
	}

	public Integer getDisplayHeight() {
		return 200;
	}

	public float getAspectRatio() {

		if (null == width || null == height) {
			return 1.5f;
		}

		return (float)this.width / (float)this.height;
	}

	public boolean getIsScary() {
		return this.roles.equals("ROLE_ADMIN");
	}

	public void setIsScary(boolean scary) {

		if (scary) {
			this.roles = "ROLE_ADMIN";
		}
		else {
			this.roles = "ROLE_USER";
		}
	}

	public boolean isValid() {
		return (null != width && null != height);
	}
}
