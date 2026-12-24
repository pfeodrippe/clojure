(ns app.core)
(defprotocol Shape (area [s]))
(defrecord Point [x y] Shape (area [_] 0))
(defn plus [a b] (+ a b))
