package com.ultikits.docs.spawn;

import com.ultikits.ultitools.config.convert.ConfigConverter;
import com.ultikits.ultitools.config.convert.ConfigConverterFor;
import com.ultikits.ultitools.config.convert.ConversionContext;
import com.ultikits.ultitools.config.convert.ConversionException;

/** Stores a position as one line of text: "10,64,-20". */
@ConfigConverterFor(BlockPoint.class)
public class BlockPointConverter implements ConfigConverter<BlockPoint> {
    @Override
    public Object toPlain(BlockPoint point, ConversionContext context) {
        return point == null ? null
                : point.x() + "," + point.y() + "," + point.z();
    }

    @Override
    public BlockPoint fromPlain(Object plain, ConversionContext context)
            throws ConversionException {
        if (plain == null) {
            return null;
        }
        try {
            String[] parts = plain.toString().split(",", -1);
            if (parts.length == 3) {
                return new BlockPoint(
                        Integer.parseInt(parts[0].strip()),
                        Integer.parseInt(parts[1].strip()),
                        Integer.parseInt(parts[2].strip()));
            }
        } catch (NumberFormatException notANumber) {
            // Falls through to the message below.
        }
        throw new ConversionException(
                "expected three whole numbers such as 10,64,-20",
                context.file(), context.path(), context.declaredType());
    }
}
