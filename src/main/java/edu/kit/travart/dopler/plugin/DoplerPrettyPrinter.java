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

import at.jku.cps.travart.core.common.IPrettyPrinter;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import edu.kit.dopler.model.Dopler;

import java.util.Arrays;
import java.util.List;

/** Implementation of IPrettyPrinter */
public class DoplerPrettyPrinter implements IPrettyPrinter<Dopler> {

    private final ISerializer<Dopler> serializer;

    /**
     * Constructor of {@link DoplerPrettyPrinter}.
     *
     * @param serializer {@link ISerializer} with the {@link Dopler} model as type variable
     */
    public DoplerPrettyPrinter(ISerializer<Dopler> serializer) {
        this.serializer = serializer;
    }

    @Override
    public String toText(Dopler model) throws NotSupportedVariabilityTypeException {
        return serializer.serialize(model);
    }

    @Override
    public List<REPRESENTATION> representations() {
        return List.of(REPRESENTATION.TEXT, REPRESENTATION.TABLE);
    }

    @Override
    public String[][] toTable(Dopler model) throws NotSupportedVariabilityTypeException {
        // The first line is the header
        return toText(model).lines().skip(1).map(DoplerPrettyPrinter::toRow).toArray(String[][]::new);
    }

    /** Only the rules can contain a semicolon. They are written in double quotes. */
    private static String[] toRow(String line) {
        String[] row = Arrays.copyOf(line.split(";", 6), 7);
        int end = row[5].lastIndexOf(';');
        row[6] = row[5].substring(end + 1);
        row[5] = row[5].substring(0, end).replaceAll("^\"|\"$", "");
        return row;
    }

    @Override
    public String toSvg(Dopler model) throws NotSupportedVariabilityTypeException {
        throw new NotSupportedVariabilityTypeException(
                "The dopler pretty printer does not support svg representation.");
    }
}
