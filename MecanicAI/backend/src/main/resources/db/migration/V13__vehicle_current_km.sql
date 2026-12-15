-- NULL indica que aún no se ha facilitado la lectura. Cero es un kilometraje válido.
ALTER TABLE vehicle ADD COLUMN current_km INTEGER CHECK (current_km BETWEEN 0 AND 2000000);
