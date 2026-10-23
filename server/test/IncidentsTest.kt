package incident.server

import incident.server.incidents.getImageUploadPath
import incident.server.utils.ImageType
import incident.shared.core.PaginatedItemResponse
import incident.shared.incidents.Category
import incident.shared.incidents.CreateIncidentRequest
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.UpdateIncidentRequest
import incident.shared.vehicles.VehicleResponse
import incident.server.vehicles.FakeVehicleRegistry
import incident.shared.users.Role
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IncidentsTest {
    @Test
    fun `list of incidents - happy path`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents") {
            authenticate(Role.ADMIN)
        }.apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun `list of incidents - no access`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents").apply {
            assertEquals(HttpStatusCode.Unauthorized, status)
        }
    }

    @Test
    fun `list of incidents - OFFICIAL is allowed through role hierarchy`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents") {
            authenticate(Role.OFFICIAL)
        }.apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun `list of incidents - USER is forbidden`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents") {
            authenticate(Role.USER)
        }.apply {
            assertEquals(HttpStatusCode.Forbidden, status)
        }
    }

    @Test
    fun `list of incidents paginated - happy path default parameters`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.get("/api/incidents/paginated") {
            authenticate(Role.OFFICIAL)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val paginated = response.body<PaginatedItemResponse<IncidentResponse>>()
        assertTrue(paginated.data.isNotEmpty())
        assertTrue(paginated.totalCount > 0)
    }

    @Test
    fun `list of incidents paginated - valid custom query parameters`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.get("/api/incidents/paginated?page=1&pageSize=2") {
            authenticate(Role.OFFICIAL)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val paginated = response.body<PaginatedItemResponse<IncidentResponse>>()
        assertEquals(2, paginated.data.size)
    }

    @Test
    fun `list of incidents paginated - invalid non-numeric parameter returns 400 Bad Request`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents/paginated?page=invalid") {
            authenticate(Role.OFFICIAL)
        }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
        }
    }

    @Test
    fun `list of incidents paginated - non-positive parameter returns 400 Bad Request`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents/paginated?page=-1") {
            authenticate(Role.OFFICIAL)
        }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
        }
    }

    @Test
    fun `my incidents - happy path`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents/my-incidents") {
            authenticate(Role.USER)
        }.apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun `my incidents - no access`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents/my-incidents").apply {
            assertEquals(HttpStatusCode.Unauthorized, status)
        }
    }

    @Test
    fun `get incident by id - OFFICIAL receives nested reporter details`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.get("/api/incidents/1") {
            authenticate(Role.OFFICIAL)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val incident = response.body<IncidentResponse>()
        assertEquals("Anne", incident.reporter?.username)
    }

    @Test
    fun `get incident by id - USER can view own incident with reporter details`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.get("/api/incidents/2") {
            authenticate(Role.USER)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val incident = response.body<IncidentResponse>()
        assertEquals("Henk", incident.reporter?.username)
    }

    @Test
    fun `get incident by id - USER cannot view other user's incident (404 Not Found)`() = testApplication {
        application {
            module(testDependencies())
        }

        client.get("/api/incidents/1") {
            authenticate(Role.USER)
        }.apply {
            assertEquals(HttpStatusCode.NotFound, status)
        }
    }

    @Test
    fun `upload image - valid png upload succeeds`() = testApplication {
        application {
            module(testDependencies())
        }

        val testFile = File(getImageUploadPath("incident1-image1.png"))
        try {
            val response = client.submitFormWithBinaryData(
                url = "/api/incidents/1/images",
                formData = formData {
                    append("description", "A photo of the sinkhole")
                    append("image", PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"sinkhole.png\"")
                    })
                }
            )

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(testFile.exists())
        } finally {
            testFile.delete()
        }
    }

    @Test
    fun `upload image - invalid extension is rejected with 400 Bad Request`() = testApplication {
        application {
            module(testDependencies())
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/incidents/1/images",
            formData = formData {
                append("image", byteArrayOf(1, 2, 3), Headers.build {
                    append(HttpHeaders.ContentType, "application/octet-stream")
                    append(HttpHeaders.ContentDisposition, "filename=\"script.exe\"")
                })
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("Invalid file type 'exe'"))
    }

    @Test
    fun `upload image - content that is not an image is rejected with 400 Bad Request`() = testApplication {
        application {
            module(testDependencies())
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/incidents/1/images",
            formData = formData {
                // an executable renamed to .png
                append("image", "MZ fake executable".toByteArray(), Headers.build {
                    append(HttpHeaders.ContentType, "image/png")
                    append(HttpHeaders.ContentDisposition, "filename=\"innocent.png\"")
                })
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("is not a valid PNG image"))
        assertTrue(File(getImageUploadPath("incident1-image1.png")).exists().not())
    }

    @Test
    fun `upload image - JPEG content with png extension is rejected`() = testApplication {
        application {
            module(testDependencies())
        }

        val response = client.submitFormWithBinaryData(
            url = "/api/incidents/1/images",
            formData = formData {
                append("image", JPEG_BYTES, Headers.build {
                    append(HttpHeaders.ContentType, "image/png")
                    append(HttpHeaders.ContentDisposition, "filename=\"photo.png\"")
                })
            }
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `image type - recognized by signature`() {
        assertEquals(ImageType.PNG, ImageType.detect(PNG_BYTES))
        assertEquals(ImageType.JPEG, ImageType.detect(JPEG_BYTES))
        assertEquals(ImageType.WEBP, ImageType.detect("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray()))
        assertNull(ImageType.detect("RIFF\u0000\u0000\u0000\u0000WAVEfmt ".toByteArray()))
        assertNull(ImageType.detect(byteArrayOf(1, 2, 3)))
        assertNull(ImageType.detect(ByteArray(0)))
    }

    @Test
    fun `upload image - skips existing file on disk and numbers sequentially`() = testApplication {
        application {
            module(testDependencies())
        }

        val file1 = File(getImageUploadPath("incident1-image1.png"))
        val file2 = File(getImageUploadPath("incident1-image2.png"))
        file1.parentFile?.mkdirs()
        file1.writeBytes(byteArrayOf(9, 9, 9))

        try {
            val response = client.submitFormWithBinaryData(
                url = "/api/incidents/1/images",
                formData = formData {
                    append("image", PNG_BYTES, Headers.build {
                        append(HttpHeaders.ContentType, "image/png")
                        append(HttpHeaders.ContentDisposition, "filename=\"photo.png\"")
                    })
                }
            )

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(file2.exists())
        } finally {
            file1.delete()
            file2.delete()
        }
    }

    @Test
    fun `create car nuisance incident - license plate is normalized`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "ab-123-c"))
        }

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals("AB123C", response.body<IncidentResponse>().licensePlate)
    }

    @Test
    fun `create car nuisance incident - invalid license plate is 400 Bad Request`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "AB-12"))
        }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
        }
    }

    @Test
    fun `create incident - license plate is ignored for other categories`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val response = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "AB123C").copy(category = Category.TRAFFIC))
        }

        assertEquals(HttpStatusCode.Created, response.status)
        assertNull(response.body<IncidentResponse>().licensePlate)
    }

    @Test
    fun `create car nuisance incident - RDW vehicle of the license plate is stored`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val created = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "GX-123-B"))
        }.body<IncidentResponse>()

        val expectedVehicle = VehicleResponse(licensePlate = "GX123B", brand = "NISSAN", model = "QASHQAI", color = "Grijs")
        assertEquals(expectedVehicle, created.vehicle)

        // stored, not just returned
        val found = client.get("/api/incidents/${created.id}") {
            authenticate(Role.OFFICIAL)
        }.body<IncidentResponse>()
        assertEquals(expectedVehicle, found.vehicle)
    }

    @Test
    fun `create car nuisance incident - unknown license plate is stored without vehicle`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val created = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "ZZ999Z"))
        }.body<IncidentResponse>()

        assertEquals("ZZ999Z", created.licensePlate)
        assertNull(created.vehicle)
    }

    @Test
    fun `create car nuisance incident - unavailable RDW still creates the incident`() = testApplication {
        application {
            module(testDependencies(vehicleRegistry = FakeVehicleRegistry(listOf(testVehicle), unavailable = true)))
        }
        val client = createJsonClient()

        val response = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "GX123B"))
        }

        assertEquals(HttpStatusCode.Created, response.status)
        val created = response.body<IncidentResponse>()
        assertEquals("GX123B", created.licensePlate)
        assertNull(created.vehicle)
    }

    @Test
    fun `update incident - other category removes license plate and vehicle`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val created = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = "GX123B"))
        }.body<IncidentResponse>()

        val updated = client.put("/api/incidents/${created.id}") {
            authenticate(Role.OFFICIAL)
            contentType(ContentType.Application.Json)
            setBody(UpdateIncidentRequest(category = Category.TRAFFIC))
        }.body<IncidentResponse>()

        assertNull(updated.licensePlate)
        assertNull(updated.vehicle)
    }

    @Test
    fun `list of incidents - newest first, also when paginated`() = testApplication {
        application {
            module(testDependencies())
        }
        val client = createJsonClient()

        val created = client.post("/api/incidents") {
            contentType(ContentType.Application.Json)
            setBody(carNuisanceRequest(licensePlate = null))
        }.body<IncidentResponse>()

        val all = client.get("/api/incidents") {
            authenticate(Role.OFFICIAL)
        }.body<List<IncidentResponse>>()
        assertEquals(created.id, all.first().id)
        assertEquals(all.sortedByDescending { it.id }, all)

        val firstPage = client.get("/api/incidents/paginated?page=1&pageSize=3") {
            authenticate(Role.OFFICIAL)
        }.body<PaginatedItemResponse<IncidentResponse>>()
        assertEquals(all.take(3).map { it.id }, firstPage.data.map { it.id })
    }

    private fun carNuisanceRequest(licensePlate: String?) = CreateIncidentRequest(
        category = Category.CAR_NUISANCE,
        description = "Car parked on the sidewalk",
        latitude = 52.37,
        longitude = 4.89,
        licensePlate = licensePlate
    )

    private companion object {
        // only the file signature is checked, so the signature followed by some bytes is enough
        val PNG_BYTES = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D)
        val JPEG_BYTES = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0x10)
    }
}
