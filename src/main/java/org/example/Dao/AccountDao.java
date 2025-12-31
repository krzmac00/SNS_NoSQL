package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.Account;

import java.util.UUID;

@Dao
public interface AccountDao {

    @Select
    Account findById(UUID id);

    @Insert
    void save(Account account);

    @Update
    void update(Account account);

    @Delete
    void delete(Account account);

    @Query("SELECT * FROM accounts")
    PagingIterable<Account> findAll();
}
