package com.learningenglish.reference;

import java.util.Optional;

import com.learningenglish.shared.error.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferenceItemServiceTest {

    @Mock
    private ReferenceItemRepository repository;

    @Spy
    private ReferenceItemMapper mapper = new ReferenceItemMapper();

    @InjectMocks
    private ReferenceItemService service;

    @Test
    void createTrimsNameAndReturnsSavedRepresentation() {
        when(repository.save(any(ReferenceItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ReferenceItemResponse result = service.create(new ReferenceItemRequest("  Sample  "));
        assertThat(result.name()).isEqualTo("Sample");
        verify(repository).save(any(ReferenceItem.class));
    }

    @Test
    void missingItemRaisesDomainException() {
        when(repository.findById(42L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(42L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Reference item not found.");
    }
}
