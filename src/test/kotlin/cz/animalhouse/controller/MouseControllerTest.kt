package cz.animalhouse.controller

import cz.animalhouse.dto.MouseRequest
import cz.animalhouse.dto.MouseResponse
import cz.animalhouse.dto.ParentCandidateResponse
import cz.animalhouse.entity.Mouse
import cz.animalhouse.service.MouseService
import cz.animalhouse.exception.DuplicateMouseAnimalNumberException

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc

import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

import java.time.LocalDate
import kotlin.Long

@WebMvcTest(
    controllers = [MouseController::class],
    properties = [
        "app.cors.allowed-origin=http://localhost:5173"
    ]
)
class MouseControllerTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @MockitoBean
    lateinit var mouseService: MouseService


    @Test
    fun shouldFindAllMice() {

        val mouse1 = createResponse(
            id = 1L,
            animalNumber = 1001,
            sex = Mouse.Sex.M
        )

        val mouse2 = createResponse(
            id = 2L,
            animalNumber = 1002,
            sex = Mouse.Sex.F
        )

        whenever(mouseService.findAll(any<Pageable>()))
            .thenReturn(
                PageImpl(listOf(mouse1, mouse2))
            )

        mockMvc.perform(
            get("/api/mice")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.content[0].id").value(1))
            .andExpect(jsonPath("$.content[0].animalNumber").value(1001))
            .andExpect(jsonPath("$.content[0].sex").value("M"))
            .andExpect(jsonPath("$.content[1].id").value(2))
            .andExpect(jsonPath("$.content[1].animalNumber").value(1002))
            .andExpect(jsonPath("$.content[1].sex").value("F"))

        verify(mouseService).findAll(any<Pageable>())
    }

    @Test
    fun shouldPassPaginationAndSortingToService() {

        whenever(mouseService.findAll(any<Pageable>()))
            .thenReturn(PageImpl(emptyList<MouseResponse>()))

        mockMvc.perform(
            get("/api/mice")
                .param("page", "2")
                .param("size", "10")
                .param("sort", "animalNumber,desc")
        )
            .andExpect(status().isOk)

        val pageableCaptor = argumentCaptor<Pageable>()

        verify(mouseService).findAll(
            pageableCaptor.capture()
        )

        val pageable = pageableCaptor.firstValue

        assertThat(pageable.pageNumber).isEqualTo(2)
        assertThat(pageable.pageSize).isEqualTo(10)

        assertThat(
            pageable.sort.getOrderFor("animalNumber")?.isDescending
        ).isTrue()
    }

    @Test
    fun shouldFindMouseById() {

        val mouse = createResponse(
            id = 1L,
            animalNumber = 1001,
            sex = Mouse.Sex.M
        )

        whenever(mouseService.findById(1L))
            .thenReturn(mouse)

        mockMvc.perform(
            get("/api/mice/1")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.animalNumber").value(1001))
            .andExpect(jsonPath("$.sex").value("M"))
            .andExpect(jsonPath("$.strainId").value(17))
            .andExpect(jsonPath("$.transgenicLineId").value(10))
            .andExpect(jsonPath("$.transgenicLineStrainCode").value("STR1"))
            .andExpect(jsonPath("$.transgenicLineStrainName").value("FIRST strain"))

        verify(mouseService).findById(1L)
    }

    @Test
    fun `getMouseById should return 404 when mouse does not exist`() {
        val id = 19L

        whenever(mouseService.findById(id))
            .thenThrow(NoSuchElementException("Mouse with id=$id not found"))

        mockMvc.perform(get("/api/mice/{id}", id))
            .andExpect(status().isNotFound)

        verify(mouseService).findById(id)
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, -1L, -19L])
    fun `getMouseById should reject non-positive id`(id: Long) {
        mockMvc.perform(get("/api/mice/{id}", id))
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @Test
    fun shouldReturnNextAnimalNumber() {
        whenever(mouseService.findNextAnimalNumber())
            .thenReturn(13)

        mockMvc.perform(
            get("/api/mice/next-animal-number")
        )
            .andExpect(status().isOk)
            .andExpect(content().string("13"))

        verify(mouseService).findNextAnimalNumber()
    }

    @Test
    fun shouldCreateMouse() {

        val response = createResponse(
            id = 1L,
            animalNumber = 1001,
            sex = Mouse.Sex.M
        )

        whenever(mouseService.create(any<MouseRequest>()))
            .thenReturn(response)

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequestJson())
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.animalNumber").value(1001))
            .andExpect(jsonPath("$.sex").value("M"))
            .andExpect(jsonPath("$.strainId").value(17))
            .andExpect(jsonPath("$.transgenicLineId").value(10))
            .andExpect(jsonPath("$.transgenicLineStrainCode").value("STR1"))
            .andExpect(jsonPath("$.transgenicLineStrainName").value("FIRST strain"))

        val requestCaptor = argumentCaptor<MouseRequest>()

        verify(mouseService).create(
            requestCaptor.capture()
        )

        val request = requestCaptor.firstValue

        assertThat(request.animalNumber).isEqualTo(1001)
        assertThat(request.sex).isEqualTo(Mouse.Sex.M)
        assertThat(request.strainId).isEqualTo(10L)
        assertThat(request.birthDate)
            .isEqualTo(LocalDate.of(2026, 1, 10))
    }

    @Test
    fun shouldUpdateMouse() {

        val response = createResponse(
            id = 1L,
            animalNumber = 2001,
            sex = Mouse.Sex.F
        )

        whenever(
            mouseService.update(
                eq(1L),
                any<MouseRequest>()
            )
        ).thenReturn(response)

        val requestJson = createRequestJson(
            animalNumber = 2001,
            sex = "F"
        )

        mockMvc.perform(
            put("/api/mice/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.animalNumber").value(2001))
            .andExpect(jsonPath("$.sex").value("F"))

        val requestCaptor = argumentCaptor<MouseRequest>()

        verify(mouseService).update(
            eq(1L),
            requestCaptor.capture()
        )

        assertThat(requestCaptor.firstValue.animalNumber)
            .isEqualTo(2001)

        assertThat(requestCaptor.firstValue.sex)
            .isEqualTo(Mouse.Sex.F)
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, -1L, -19L])
    fun `updateMouse should reject non-positive id`(id: Long) {
        mockMvc.perform(
            put("/api/mice/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequestJson(animalNumber = 2001))
        )
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @Test
    fun shouldDeleteMouse() {

        mockMvc.perform(
            delete("/api/mice/1")
        )
            .andExpect(status().isNoContent)
            .andExpect(content().string(""))

        verify(mouseService).delete(1L)
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, -1L, -19L])
    fun `deleteMouse should reject non-positive id`(id: Long) {
        mockMvc.perform(delete("/api/mice/{id}", id))
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @Test
    fun shouldReturn404WhenFindingMissingMouse() {

        whenever(mouseService.findById(999L))
            .thenThrow(
                NoSuchElementException(
                    "Mouse with id=999 not found"
                )
            )

        mockMvc.perform(
            get("/api/mice/999")
        )
            .andExpect(status().isNotFound)

        verify(mouseService).findById(999L)
    }

    @Test
    fun shouldReturn404WhenUpdatingMissingMouse() {

        whenever(
            mouseService.update(
                eq(999L),
                any<MouseRequest>()
            )
        ).thenThrow(
            NoSuchElementException(
                "Mouse with id=999 not found"
            )
        )

        mockMvc.perform(
            put("/api/mice/999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequestJson())
        )
            .andExpect(status().isNotFound)

        verify(mouseService).update(
            eq(999L),
            any<MouseRequest>()
        )
    }

    @Test
    fun shouldReturn404WhenDeletingMissingMouse() {

        doThrow(
            NoSuchElementException(
                "Mouse with id=999 not found"
            )
        ).whenever(mouseService).delete(999L)

        mockMvc.perform(
            delete("/api/mice/999")
        )
            .andExpect(status().isNotFound)

        verify(mouseService).delete(999L)
    }

    @Test
    fun shouldReturn409WhenCreatingMouseWithDuplicateAnimalNumber() {

        whenever(
            mouseService.create(any<MouseRequest>())
        ).thenThrow(
            DuplicateMouseAnimalNumberException(1001)
        )

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createRequestJson())
        )
            .andExpect(status().isConflict)

        verify(mouseService).create(any<MouseRequest>())
    }

    @Test
    fun shouldReturn409WhenUpdatingMouseWithDuplicateAnimalNumber() {

        whenever(
            mouseService.update(
                eq(1L),
                any<MouseRequest>()
            )
        ).thenThrow(
            DuplicateMouseAnimalNumberException(2001)
        )

        mockMvc.perform(
            put("/api/mice/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    createRequestJson(animalNumber = 2001)
                )
        )
            .andExpect(status().isConflict)

        verify(mouseService).update(
            eq(1L),
            any<MouseRequest>()
        )
    }

    @Test
    fun shouldReturn400WhenDeathDateIsBeforeBirthDate() {

        whenever(
            mouseService.create(any<MouseRequest>())
        ).thenThrow(
            IllegalArgumentException(
                "Death date cannot be before birth date"
            )
        )

        val requestJson = """
        {
            "animalNumber": 1001,
            "sex": "M",
            "strainId": 10,
            "strainTransgenicLineId": 13,
            "birthDate": "2026-01-10",
            "deathDate": "2026-01-09"
        }
    """.trimIndent()

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
        )
            .andExpect(status().isBadRequest)

        verify(mouseService).create(any<MouseRequest>())
    }

    @Test
    fun shouldReturn400WhenSexIsInvalid() {

        val requestJson = """
        {
            "animalNumber": 1001,
            "sex": "X",
            "strainId": 10,
            "strainTransgenicLineId": 7,
        }
    """.trimIndent()

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
        )
            .andExpect(status().isBadRequest)

        verify(
            mouseService,
            org.mockito.kotlin.never()
        ).create(any<MouseRequest>())
    }

    @Test
    fun shouldReturn400WhenAnimalNumberIsNegative() {

        val requestJson = createRequestJson(
            animalNumber = -1
        )

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson)
        )
            .andExpect(status().isBadRequest)

        verify(
            mouseService,
            org.mockito.kotlin.never()
        ).create(any<MouseRequest>())
    }

    @Test
    fun `should create mouse with parent animal numbers`() {
        whenever(mouseService.create(any()))
            .thenReturn(
                createResponse(
                    id = 13L,
                    sex = Mouse.Sex.F,
                    animalNumber = 7301,
                    // and tested
                    motherAnimalNumber = 26010101,
                    fatherAnimalNumber = 26010102
                )
            )

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(/* request */
                    """
                    {
                      "animalNumber": 7301,
                      "sex": "F",
                      "strainId": 1,
                      "strainTransgenicLineId": 13,
                      "motherAnimalNumber": 26010101,
                      "fatherAnimalNumber": 26010102
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(13))
            // tested :
            .andExpect(jsonPath("$.motherAnimalNumber").value(26010101))
            .andExpect(jsonPath("$.fatherAnimalNumber").value(26010102))
    }

    @Test
    fun `should return bad request for invalid parent relation`() {
        whenever(mouseService.create(any()))
            .thenThrow(
                IllegalArgumentException(
                    "Mother must be female."
                )
            )

        mockMvc.perform(
            post("/api/mice")
                .contentType(MediaType.APPLICATION_JSON)
                .content(/* request */
                    """
                    {
                      "animalNumber": 7301,
                      "sex": "F",
                      "strainId": 1,
                      "strainTransgenicLineId": 11,
                      "motherAnimalNumber": 26010101,
                      "fatherAnimalNumber": 26010102
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isBadRequest)

    }

    @Test
    fun `should return ParentCandidtes`(){
        val parent1 = ParentCandidateResponse(
            id = 1L,
            animalNumber = 431001
        )

        val parent2 = ParentCandidateResponse(
            id = 2L,
            animalNumber = 431002
        )

        whenever(mouseService.findParentCandidates(
            any<String>(),
            any<Long>(),
            eq("F")))
            .thenReturn(
                listOf(parent1, parent2)
            )

        mockMvc.perform(
            get("/api/mice/parent-candidates")
                .param("infix", "431")
                .param("sex", "F")
                .param("strainId", "1913")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[1].id").value(2))
            .andExpect(jsonPath("$[0].animalNumber").value(431001))
            .andExpect(jsonPath("$[1].animalNumber").value(431002))

        verify(mouseService).findParentCandidates("431", 1913L, "F")
    }

    @Test
    fun `getParentCandidates should accept empty infix`() {
        val parent1 = ParentCandidateResponse(
            id = 1L,
            animalNumber = 431001
        )

        val parent2 = ParentCandidateResponse(
            id = 2L,
            animalNumber = 431002
        )

        whenever(mouseService.findParentCandidates(
            any<String>(),
            any<Long>(),
            eq("F")))
            .thenReturn(
                listOf(parent1, parent2)
            )

        mockMvc.perform(
            get("/api/mice/parent-candidates")
                .param("infix", "")
                .param("sex", "F")
                .param("strainId", "1913")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[1].id").value(2))
            .andExpect(jsonPath("$[0].animalNumber").value(431001))
            .andExpect(jsonPath("$[1].animalNumber").value(431002))

        verify(mouseService).findParentCandidates("", 1913L, "F")
    }

    @Test
    fun `getParentCandidates should return bad request when strainId is missing`() {
        mockMvc.perform(
            get("/api/mice/parent-candidates")
                .param("infix", "")
                .param("sex", "F")
        )
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @Test
    fun `getParentCandidates should return bad request when strainId is invalid`() {
        mockMvc.perform(
            get("/api/mice/parent-candidates")
                .param("infix", "")
                .param("sex", "F")
                .param("strainId", "Should Be a Long >= 1")
        )
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @ParameterizedTest
    @ValueSource(strings = ["-1913", "0"])
    fun `getParentCandidates should return bad request when strainId is non-positive`(
        strainId: String
    ) {
        mockMvc.perform(
            get("/api/mice/parent-candidates")
                .param("infix", "31")
                .param("sex", "F")
                .param("strainId", strainId)
        )
            .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }

    @Test
    fun `should return MatingCandidtes`(){
        val parentCandidateRes1 = ParentCandidateResponse(
            id = 1L,
            animalNumber = 7913,
            strainCode = "STR1", strainName = "Str - Name 1",
            name = "TRLine-1"
        )

        val parentCandidateRes2 = ParentCandidateResponse(
            id = 2L,
            animalNumber = 7919,
            strainCode = "STR2", strainName = "Str - Name 2",
            name = "TRLine-2"
        )

        whenever(mouseService.findCandidatesForFutureParents(
            eq("M"), eq(7L)))
            .thenReturn(
                listOf(parentCandidateRes1, parentCandidateRes2)
            )

        mockMvc.perform(
            get("/api/mice/mating-candidates")
                .param("sex", "M")
                .param("transgenicLineId", 7L.toString())
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[1].id").value(2))
            .andExpect(jsonPath("$[0].animalNumber").value(7913))
            .andExpect(jsonPath("$[1].animalNumber").value(7919))
            .andExpect(jsonPath("$[0].strainCode").value("STR1"))
            .andExpect(jsonPath("$[1].strainCode").value("STR2"))
            .andExpect(jsonPath("$[0].strainName").value("Str - Name 1"))
            .andExpect(jsonPath("$[1].strainName").value("Str - Name 2"))
            .andExpect(jsonPath("$[0].name").value("TRLine-1"))
            .andExpect(jsonPath("$[1].name").value("TRLine-2"))

        verify(mouseService).findCandidatesForFutureParents(any<String>(), any<Long>())
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, -1L, -13L])
    fun `getMatingCandidates should reject non-positive transgenicLineId`(
        transgenicLineId: Long
    ) {
        mockMvc.perform(get("/api/mice/mating-candidates")
            .param("sex", "M")
            .param("transgenicLineId", transgenicLineId.toString())
        )
        .andExpect(status().isBadRequest)

        verifyNoInteractions(mouseService)
    }


    // -------------------------------------------------
    // Helpers
    // -------------------------------------------------

    private fun createResponse(
        id: Long,
        animalNumber: Int,
        sex: Mouse.Sex,
        motherAnimalNumber: Int? = null,
        fatherAnimalNumber: Int? = null
    ): MouseResponse =
        MouseResponse(
            id = id,
            animalNumber = animalNumber,
            sex = sex,
            strainId = 17L,
            transgenicLineId = 10L,
            transgenicLineStrainCode = "STR1",
            transgenicLineStrainName = "FIRST strain",
            transgenicLineName = null,
            labProcedureId = null,
            motherAnimalNumber = motherAnimalNumber,
            fatherAnimalNumber = fatherAnimalNumber,
            birthDate = LocalDate.of(2026, 1, 10),
            deathDate = null,
            room = "A1",
            rack = "R2",
            cage = "C5",
            origin = "Prague",
            note = null
        )

    private fun createRequestJson(
        animalNumber: Int = 1001,
        sex: String = "M"
    ): String =
        """
        {
            "animalNumber": $animalNumber,
            "sex": "$sex",
            "strainId": 10,
            "strainTransgenicLineId": 19,
            "birthDate": "2026-01-10",
            "room": "A1",
            "rack": "R2",
            "cage": "C5",
            "origin": "Prague"
        }
        """.trimIndent()
}