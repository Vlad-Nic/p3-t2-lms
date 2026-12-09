package com.revature.p2.team.lms.content.dto;

import com.revature.p2.team.lms.content.domain.ResourceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CreateResourceRequestTest {

    private CreateResourceRequest request;

    @BeforeEach
    void setUp() {
        request = new CreateResourceRequest();
    }

    // ---------------------------------------------------------------
    // Constructor coverage
    // ---------------------------------------------------------------
    @Test
    @DisplayName("Default constructor creates non-null instance with null fields")
    void defaultConstructor_createsInstance() {
        assertNotNull(request);
        assertNull(request.getTitle());
        assertNull(request.getDescription());
        assertNull(request.getResourceType());
        assertNull(request.getResourceUrl());
        assertNull(request.getFileName());
        assertNull(request.getMimeType());
        assertNull(request.getCreatedBy());
    }

    // ---------------------------------------------------------------
    // Title
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setTitle/getTitle round-trip")
    void title_setAndGet() {
        request.setTitle("Java Basics");
        assertEquals("Java Basics", request.getTitle());
    }

    @Test
    @DisplayName("setTitle accepts null")
    void title_setNull() {
        request.setTitle("non-null");
        request.setTitle(null);
        assertNull(request.getTitle());
    }

    @Test
    @DisplayName("setTitle accepts empty string")
    void title_setEmpty() {
        request.setTitle("");
        assertEquals("", request.getTitle());
    }

    // ---------------------------------------------------------------
    // Description
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setDescription/getDescription round-trip")
    void description_setAndGet() {
        request.setDescription("Introductory material");
        assertEquals("Introductory material", request.getDescription());
    }

    @Test
    @DisplayName("setDescription accepts null")
    void description_setNull() {
        request.setDescription("value");
        request.setDescription(null);
        assertNull(request.getDescription());
    }

    // ---------------------------------------------------------------
    // ResourceType
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setResourceType/getResourceType round-trip")
    void resourceType_setAndGet() {
        // Use first enum constant to avoid assuming a specific enum shape
        ResourceType type = ResourceType.values()[0];
        request.setResourceType(type);
        assertEquals(type, request.getResourceType());
    }

    @Test
    @DisplayName("setResourceType accepts null")
    void resourceType_setNull() {
        request.setResourceType(ResourceType.values()[0]);
        request.setResourceType(null);
        assertNull(request.getResourceType());
    }

    @Test
    @DisplayName("Iterating all ResourceType values can be stored")
    void resourceType_allValues() {
        for (ResourceType type : ResourceType.values()) {
            request.setResourceType(type);
            assertEquals(type, request.getResourceType());
        }
    }

    // ---------------------------------------------------------------
    // ResourceUrl
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setResourceUrl/getResourceUrl round-trip")
    void resourceUrl_setAndGet() {
        request.setResourceUrl("https://example.com/resource");
        assertEquals("https://example.com/resource", request.getResourceUrl());
    }

    @Test
    @DisplayName("setResourceUrl accepts null")
    void resourceUrl_setNull() {
        request.setResourceUrl("https://example.com");
        request.setResourceUrl(null);
        assertNull(request.getResourceUrl());
    }

    // ---------------------------------------------------------------
    // FileName
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setFileName/getFileName round-trip")
    void fileName_setAndGet() {
        request.setFileName("notes.pdf");
        assertEquals("notes.pdf", request.getFileName());
    }

    @Test
    @DisplayName("setFileName accepts null")
    void fileName_setNull() {
        request.setFileName("file");
        request.setFileName(null);
        assertNull(request.getFileName());
    }

    // ---------------------------------------------------------------
    // MimeType
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setMimeType/getMimeType round-trip")
    void mimeType_setAndGet() {
        request.setMimeType("application/pdf");
        assertEquals("application/pdf", request.getMimeType());
    }

    @Test
    @DisplayName("setMimeType accepts null")
    void mimeType_setNull() {
        request.setMimeType("text/plain");
        request.setMimeType(null);
        assertNull(request.getMimeType());
    }

    // ---------------------------------------------------------------
    // CreatedBy
    // ---------------------------------------------------------------
    @Test
    @DisplayName("setCreatedBy/getCreatedBy round-trip")
    void createdBy_setAndGet() {
        request.setCreatedBy(42L);
        assertEquals(42L, request.getCreatedBy());
    }

    @Test
    @DisplayName("setCreatedBy accepts null")
    void createdBy_setNull() {
        request.setCreatedBy(1L);
        request.setCreatedBy(null);
        assertNull(request.getCreatedBy());
    }

    @Test
    @DisplayName("setCreatedBy accepts zero and negative values")
    void createdBy_edgeCases() {
        request.setCreatedBy(0L);
        assertEquals(0L, request.getCreatedBy());
        request.setCreatedBy(-1L);
        assertEquals(-1L, request.getCreatedBy());
    }

    // ---------------------------------------------------------------
    // Full object population
    // ---------------------------------------------------------------
    @Test
    @DisplayName("All fields populated and retrieved correctly")
    void allFields_populated() {
        ResourceType type = ResourceType.values()[0];

        request.setTitle("Title");
        request.setDescription("Description");
        request.setResourceType(type);
        request.setResourceUrl("https://example.com");
        request.setFileName("file.png");
        request.setMimeType("image/png");
        request.setCreatedBy(99L);

        assertEquals("Title", request.getTitle());
        assertEquals("Description", request.getDescription());
        assertEquals(type, request.getResourceType());
        assertEquals("https://example.com", request.getResourceUrl());
        assertEquals("file.png", request.getFileName());
        assertEquals("image/png", request.getMimeType());
        assertEquals(99L, request.getCreatedBy());
    }
}