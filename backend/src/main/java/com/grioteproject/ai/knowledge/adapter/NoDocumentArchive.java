package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.DocumentArchive;

/** No object storage: the work is indexed and its original file is fetched again when needed. */
public class NoDocumentArchive implements DocumentArchive {

    @Override
    public String keep(String sourceRef, String contentHash, String mediaType, byte[] content) {
        return null;
    }
}
