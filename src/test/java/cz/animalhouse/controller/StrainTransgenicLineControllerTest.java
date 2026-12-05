package cz.animalhouse.controller;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import cz.animalhouse.exception.DuplicateStrainTransgenicLineException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import cz.animalhouse.dto.StrainTransgenicLineRequest;
import cz.animalhouse.dto.StrainTransgenicLineResponse;
import cz.animalhouse.service.StrainTransgenicLineService;

@WebMvcTest(StrainTransgenicLineController.class)
class StrainTransgenicLineControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StrainTransgenicLineService transgenicLineService;

    @Test
    void shouldReturnAllTransgenicLines() throws Exception {

        StrainTransgenicLineResponse line1 =
                new StrainTransgenicLineResponse(
                        10L,
                        1L,
                        "C57BL6",
                        "C57BL/6",
                        "OT-I");

        StrainTransgenicLineResponse line2 =
                new StrainTransgenicLineResponse(
                        11L,
                        1L,
                        "C57BL6_2",
                        "C57BL/6/2",
                        "OT-II");

        when(transgenicLineService.findAll())
                .thenReturn(List.of(line1, line2));

        mockMvc.perform(
                        get("/api/transgenic-lines"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("OT-I"))
                .andExpect(jsonPath("$[1].name").value("OT-II"))
                .andExpect(jsonPath("$[0].strainId").value(1))
                .andExpect(jsonPath("$[1].id").value(11))
                .andExpect(jsonPath("$[0].strainCode").value("C57BL6"))
                .andExpect(jsonPath("$[1].strainName").value("C57BL/6/2"))
                ;
    }

    @Test
    void shouldReturnAllTransgenicLinesGroupedByStrainId() throws Exception {

        StrainTransgenicLineResponse line11 =
                new StrainTransgenicLineResponse(
                        10L,
                        1L,
                        "C57BL6",
                        "C57BL/6",
                        "OT-I");

        StrainTransgenicLineResponse line12 =
                new StrainTransgenicLineResponse(
                        11L,
                        1L,
                        "C57BL6_2",
                        "C57BL/6/2",
                        "OT-II");

        StrainTransgenicLineResponse line21 =
                new StrainTransgenicLineResponse(
                        20L,
                        2L,
                        "STR2",
                        "STR II",
                        "A");

        StrainTransgenicLineResponse line22 =
                new StrainTransgenicLineResponse(
                        21L,
                        2L,
                        "STR2",
                        "STR II",
                        "B");

        StrainTransgenicLineResponse line31 =
                new StrainTransgenicLineResponse(
                        31L,
                        3L,
                        "THIRD",
                        "_3_",
                        "MOD");

        when(transgenicLineService.findAllGroupedByStrainId())
                .thenReturn(Map.of(
                        1L, List.of(line11, line12),
                        2L, List.of(line21, line22),
                        3L, List.of(line31)
                ));

        mockMvc.perform(
                        get("/api/transgenic-lines/grouped-by-strain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap())
                .andExpect(jsonPath("$.length()").value(3))

                .andExpect(jsonPath("$['1']").isArray())
                .andExpect(jsonPath("$['1'].length()").value(2))
                .andExpect(jsonPath("$['1'][0].id").value(line11.id()))
                .andExpect(jsonPath("$['1'][1].id").value(line12.id()))
                .andExpect(jsonPath("$['1'][*].strainId").value(everyItem(is(1))))
                .andExpect(jsonPath("$['1'][0].name").value("OT-I"))
                .andExpect(jsonPath("$['1'][1].name").value("OT-II"))

                .andExpect(jsonPath("$['2']").isArray())
                .andExpect(jsonPath("$['2'].length()").value(2))
                .andExpect(jsonPath("$['2'][0].id").value(line21.id()))
                .andExpect(jsonPath("$['2'][1].id").value(line22.id()))
                .andExpect(jsonPath("$['2'][*].strainId").value(everyItem(is(2))))
                .andExpect(jsonPath("$['2'][0].name").value("A"))
                .andExpect(jsonPath("$['2'][1].name").value("B"))

                .andExpect(jsonPath("$['3']").isArray())
                .andExpect(jsonPath("$['3'].length()").value(1))
                .andExpect(jsonPath("$['3'][0].id").value(line31.id()))
                .andExpect(jsonPath("$['3'][0].strainId").value(3))
                .andExpect(jsonPath("$['3'][0].name").value("MOD"));

        verify(transgenicLineService).findAllGroupedByStrainId();
    }

    @Test
    void shouldCreateTransgenicLine() throws Exception {

        StrainTransgenicLineRequest request =
                new StrainTransgenicLineRequest(
                        1L,
                        "OT-I");

        StrainTransgenicLineResponse response =
                new StrainTransgenicLineResponse(
                        10L,
                        1L,
                        "C57BL6",
                        "C57BL/6",
                        "OT-I");

        when(transgenicLineService.create(request))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/transgenic-lines")
                                .contentType(
                                        MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "strainId": 1,
                                          "name": "OT-I"
                                        }
                                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.strainId").value(1))
                .andExpect(jsonPath("$.strainCode")
                        .value("C57BL6"))
                .andExpect(jsonPath("$.strainName")
                        .value("C57BL/6"))
                .andExpect(jsonPath("$.name")
                        .value("OT-I"));
    }

    @Test
    void shouldRejectInvalidCreateRequest() throws Exception {

        mockMvc.perform(
                        post("/api/transgenic-lines")
                                .contentType(
                                        MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "strainId": null,
                                          "name": ""
                                        }
                                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldDeleteExistingTransgenicLine()
            throws Exception {

        when(transgenicLineService.delete(10L))
                .thenReturn(true);

        mockMvc.perform(
                        delete("/api/transgenic-lines/10"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void shouldReturnNotFoundWhenDeletingMissingLine()
            throws Exception {

        when(transgenicLineService.delete(999L))
                .thenReturn(false);

        mockMvc.perform(
                        delete("/api/transgenic-lines/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnConflictWhenCreatingDuplicateStrainTransgenicLine()
            throws Exception {

        StrainTransgenicLineRequest request =
                new StrainTransgenicLineRequest(1L, "OT-I");

        when(transgenicLineService.create(request))
                .thenThrow(
                        new DuplicateStrainTransgenicLineException(1L, "OT-I")
                );

        mockMvc.perform(
                        post("/api/transgenic-lines")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                      "strainId": 1,
                                      "name": "OT-I"
                                    }
                                    """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("StrainTransgenicLine with strainId=1 and name=OT-I already exists"));

        verify(transgenicLineService).create(request);
    }
}