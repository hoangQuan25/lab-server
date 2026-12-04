package com.lab.demo.exception;

public class BookmarkNotFoundException extends RuntimeException {

	public BookmarkNotFoundException() {
		super("Bookmark not found");
	}
}
