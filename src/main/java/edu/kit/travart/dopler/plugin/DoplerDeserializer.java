/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Yannick Kraml
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2024 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.plugin;

import at.jku.cps.travart.core.common.Format;
import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import edu.kit.dopler.common.DoplerUtils;
import edu.kit.dopler.exceptions.DoplerParseException;
import edu.kit.dopler.model.Dopler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Implementation of {@link IDeserializer}  with the {@link Dopler} model as type variable.
 */
public class DoplerDeserializer implements IDeserializer<Dopler> {

    /** First line of every decision model. */
    public static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if";

    private static final String MODEL_NAME = "MODEL_NAME";

    @Override
    public Dopler deserialize(String s, Format format) throws NotSupportedVariabilityTypeException {
        if (!format.equals(new CsvFormat())) {
            throw new NotSupportedVariabilityTypeException("Unsupported format!");
        }

        // The parser expects the header in the first line and a line break after every decision
        List<String> lines = s.lines().filter(line -> !line.isBlank()).toList();
        if (lines.size() == 1 && lines.getFirst().equals(HEADER)) {
            // The parser cannot read a model without decisions
            return new Dopler(new LinkedHashSet<>(), new HashSet<>(), new HashSet<>(), MODEL_NAME);
        }

        try {
            // The library only reads files
            Path file = Files.createTempFile("travart", ".csv");
            try {
                Files.writeString(file, String.join("\n", lines) + "\n");
                Dopler model = DoplerUtils.readDOPLERModelFromFile(file);
                model.setName(MODEL_NAME);
                return model;
            } finally {
                Files.delete(file);
            }
        } catch (IOException | DoplerParseException e) {
            throw new NotSupportedVariabilityTypeException(e);
        }
    }

    @Override
    public Iterable<Format> supportedFormats() {
        return List.of(new CsvFormat());
    }
}
