package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.exception.BookNotFoundException;
import com.aivle.bookapp.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository bookRepository;

    // 조회 (read/all)
    @Transactional(readOnly = true)
    public List<Book> findAll() {
        return bookRepository.findAll();
    }

    // 조회 (read/id)
    @Transactional(readOnly = true)
    public Book findById(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
    }

    // 생성 (create)
    @Transactional
    public Book create(Book book){
        return bookRepository.save(book);
    }

    // 수정 (update)
    @Transactional
    public Book update(Long id, Book book){
        Book saved = findById(id);

        if(book.getTitle() != null) {
            saved.setTitle(book.getTitle());
        }

        if(book.getContent() != null) {
            saved.setContent(book.getContent());
        }

        if(book.getCoverImageUrl() != null) {
            saved.setCoverImageUrl(book.getCoverImageUrl());
        }

        return bookRepository.save(saved);
    }

    // 삭제 (delete)
    @Transactional
    public void delete(Long id){
        if(!bookRepository.existsById(id)){
            throw new BookNotFoundException(id);
        }

        bookRepository.deleteById(id);
    }

}
