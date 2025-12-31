package org.example.Dao;

import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.AccountByEmail;

@Dao
public interface AccountByEmailDao {

    @Select
    AccountByEmail findByEmail(String email);

    @Insert
    void save(AccountByEmail account);

    @Update
    void update(AccountByEmail account);

    @Delete
    void delete(AccountByEmail account);
}
